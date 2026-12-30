import { DurableObject } from 'cloudflare:workers'

export interface Env { ASSETS: Fetcher; VAULTS: DurableObjectNamespace<UserVault>; TRIES?: RateLimit }
type Change = { name: string; base: number; blob: string }
type Remote = { name: string; rev: number; blob: string }

const LIMITS = { blob: 12_000, batch: 200, rows: 60_000, bytes: 60_000_000, devices: 20, tries: 10 }
const DAY = 86_400_000, SESSION = 180 * DAY, PAUSE = 15 * 60_000
const enc = new TextEncoder()
const b64 = (b: ArrayBuffer | Uint8Array) => btoa(String.fromCharCode(...new Uint8Array(b as ArrayBuffer))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
const token = (n = 32) => b64(crypto.getRandomValues(new Uint8Array(n)))
const sha = async (s: string) => b64(await crypto.subtle.digest('SHA-256', enc.encode(s)))
interface Vault { v: 1; nonce: string; key: string }
interface Account { auth: string; vault: Vault; rauth: string; rvault: Vault }
/** Which of the two ways in: the password, or the recovery code. */
type Way = 'auth' | 'rauth'

/** One person's synced copy. Everything in it is sealed on their device first; this only stores, numbers and hands back. */
export class UserVault extends DurableObject<Env> {
  private sql = this.ctx.storage.sql
  /** Nothing is written for an address nobody has signed up with, so guessing addresses leaves nothing behind. */
  private ready: boolean
  constructor(ctx: DurableObjectState, env: Env) { super(ctx, env); this.ready = this.sql.exec("SELECT 1 FROM sqlite_master WHERE name = 'facts'").toArray().length > 0 }
  private tables() {
    this.sql.exec(`CREATE TABLE IF NOT EXISTS rows (name TEXT PRIMARY KEY, rev INTEGER NOT NULL, blob TEXT NOT NULL) WITHOUT ROWID;
      CREATE INDEX IF NOT EXISTS by_rev ON rows (rev);
      CREATE TABLE IF NOT EXISTS devices (hash TEXT PRIMARY KEY, id TEXT NOT NULL, label TEXT NOT NULL, email TEXT NOT NULL, made INTEGER NOT NULL, seen INTEGER NOT NULL);
      CREATE TABLE IF NOT EXISTS facts (k TEXT PRIMARY KEY, v TEXT NOT NULL);`)
    this.ready = true
  }
  private fact(k: string) { return this.sql.exec<{ v: string }>('SELECT v FROM facts WHERE k = ?', k).toArray()[0]?.v }
  private setFact(k: string, v: string) { this.sql.exec('INSERT INTO facts (k, v) VALUES (?, ?) ON CONFLICT (k) DO UPDATE SET v = excluded.v', k, v) }
  private get seq() { return Number(this.fact('seq') ?? 0) }

  async addDevice(hash: string, label: string, email: string) {
    const now = Date.now()
    this.sql.exec('DELETE FROM devices WHERE seen < ?', now - SESSION)
    this.sql.exec('INSERT INTO devices (hash, id, label, email, made, seen) VALUES (?, ?, ?, ?, ?, ?)', hash, token(9), label.slice(0, 60), email, now, now)
    this.sql.exec('DELETE FROM devices WHERE hash NOT IN (SELECT hash FROM devices ORDER BY seen DESC LIMIT ?)', LIMITS.devices)
  }
  async device(hash: string) {
    if (!this.ready) return null
    const d = this.sql.exec<{ id: string; email: string; seen: number }>('SELECT id, email, seen FROM devices WHERE hash = ?', hash).toArray()[0], now = Date.now()
    if (!d || d.seen < now - SESSION) return null
    if (d.seen < now - DAY / 4) this.sql.exec('UPDATE devices SET seen = ? WHERE hash = ?', now, hash)
    return { id: d.id, email: d.email }
  }
  async devices() { return this.sql.exec<{ id: string; label: string; made: number; seen: number }>('SELECT id, label, made, seen FROM devices ORDER BY seen DESC').toArray() }
  async dropDevice(id: string) { this.sql.exec('DELETE FROM devices WHERE id = ?', id); for (const ws of this.ctx.getWebSockets(id)) ws.close(4001, 'signed out') }

  async signUp(a: Account) {
    if (this.ready && this.fact('auth')) return false
    this.tables(); await this.setAccount(a); return true
  }
  private async setAccount(a: Partial<Account>) {
    // Only a hash is kept of what signs you in, so even a copy of this database can't be used to sign in.
    const auth = a.auth && await sha(a.auth), rauth = a.rauth && await sha(a.rauth)
    if (auth) this.setFact('auth', auth); if (rauth) this.setFact('rauth', rauth)
    if (a.vault) this.setFact('vault', JSON.stringify(a.vault)); if (a.rvault) this.setFact('rvault', JSON.stringify(a.rvault))
  }
  /** The locked key when [secret] is right. After ten wrong tries in a row nobody can try again for a while; devices already in carry on. */
  async check(way: Way, secret: string): Promise<{ vault: Vault } | 'wrong' | 'wait'> {
    if (!this.ready || !this.fact('auth')) return 'wrong'
    const given = await sha(secret), now = Date.now(); if (Number(this.fact('until') ?? 0) > now) return 'wait'
    if (given !== this.fact(way)) { const bad = Number(this.fact('bad') ?? 0) + 1; this.setFact('bad', String(bad % LIMITS.tries)); if (bad >= LIMITS.tries) this.setFact('until', String(now + PAUSE)); return 'wrong' }
    this.setFact('bad', '0'); return { vault: JSON.parse(this.fact(way === 'auth' ? 'vault' : 'rvault')!) }
  }
  /** A new password or code. [keep] is the device that asked; with a new password every other one has to sign in again. */
  async change(a: Partial<Account>, keep?: string) {
    await this.setAccount(a); if (!a.auth) return
    for (const d of await this.devices()) if (d.id !== keep) await this.dropDevice(d.id)
  }

  async pull(since: number) {
    const rows = this.sql.exec<Remote>('SELECT name, rev, blob FROM rows WHERE rev > ? ORDER BY rev LIMIT 501', since).toArray(), more = rows.length > 500
    if (more) rows.pop()
    return { rows, more, seq: more ? rows[rows.length - 1].rev : Math.max(since, this.seq), epoch: this.epoch() }
  }
  /** Changes when the synced copy is wiped, so a device never mistakes a fresh start for "nothing new". */
  private epoch() { let e = this.fact('epoch'); if (!e) this.setFact('epoch', e = token(9)); return e }
  async push(changes: Change[], from: string) {
    return this.ctx.storage.transactionSync(() => {
      let seq = this.seq, count = Number(this.fact('count') ?? 0), bytes = Number(this.fact('bytes') ?? 0)
      const start = seq, done: { name: string; rev: number }[] = [], clash: Remote[] = []
      for (const c of changes) {
        const now = this.sql.exec<Remote>('SELECT name, rev, blob FROM rows WHERE name = ?', c.name).toArray()[0]
        if ((now?.rev ?? 0) !== c.base) { if (now) clash.push(now); else { /* wiped since: take it as new */ } if (now) continue }
        if (!now) count++
        bytes += c.blob.length - (now?.blob.length ?? 0)
        if (count > LIMITS.rows || bytes > LIMITS.bytes) throw new Error('full')
        this.sql.exec('INSERT INTO rows (name, rev, blob) VALUES (?, ?, ?) ON CONFLICT (name) DO UPDATE SET rev = excluded.rev, blob = excluded.blob', c.name, ++seq, c.blob)
        done.push({ name: c.name, rev: seq })
      }
      if (seq !== start) {
        this.setFact('seq', String(seq)); this.setFact('count', String(count)); this.setFact('bytes', String(bytes))
        for (const ws of this.ctx.getWebSockets()) if (!this.ctx.getTags(ws).includes(from)) try { ws.send(String(seq)) } catch { /* it's closing */ }
      }
      return { seq, done, clash, epoch: this.epoch() }
    })
  }
  /** For a forgotten password, from a device that's still in: the synced records go, and this account starts afresh with a new key. */
  async startAgain(a: Account, keep: string) {
    this.sql.exec('DELETE FROM rows; DELETE FROM facts;'); await this.change(a, keep)
  }
  async forget() { for (const ws of this.ctx.getWebSockets()) ws.close(4001, 'signed out'); await this.ctx.storage.deleteAll(); this.ready = false }

  async fetch(req: Request) {
    const pair = new WebSocketPair(); this.ctx.acceptWebSocket(pair[1], [req.headers.get('x-device')!])
    this.ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair('ping', 'pong'))
    return new Response(null, { status: 101, webSocket: pair[0] })
  }
  webSocketMessage() { /* Devices only listen here. */ }
  webSocketClose(ws: WebSocket, code: number) { try { ws.close(code === 1005 || code === 1006 ? 1000 : code) } catch { /* already closed */ } }
}

const json = (o: unknown, status = 200, headers: Record<string, string> = {}) => new Response(JSON.stringify(o), { status, headers: { 'content-type': 'application/json', 'cache-control': 'no-store', 'x-content-type-options': 'nosniff', ...headers } })
const fail = (status: number, message: string) => json({ error: message }, status)
const cookies = (r: Request) => Object.fromEntries((r.headers.get('cookie') ?? '').split(/;\s*/).map(c => { const i = c.indexOf('='); return [c.slice(0, i), c.slice(i + 1)] }))
const isLocal = (u: URL) => u.hostname === '127.0.0.1' || u.hostname === 'localhost'
const cookie = (u: URL, name: string, v: string, seconds: number) => `${name}=${v}; Path=/; HttpOnly; SameSite=Lax; Max-Age=${seconds}${isLocal(u) ? '' : '; Secure'}`
const deviceLabel = (ua: string) => {
  const on = /iPhone/.test(ua) ? 'iPhone' : /iPad/.test(ua) ? 'iPad' : /Android/.test(ua) ? 'Android phone' : /Macintosh/.test(ua) ? 'Mac' : /Windows/.test(ua) ? 'Windows PC' : /CrOS/.test(ua) ? 'Chromebook' : /Linux/.test(ua) ? 'Linux computer' : 'Device'
  const by = /Edg\//.test(ua) ? 'Edge' : /Firefox\//.test(ua) ? 'Firefox' : /Chrome\//.test(ua) ? 'Chrome' : /Safari\//.test(ua) ? 'Safari' : ''
  return by ? `${on}, ${by}` : on
}
const vaultOf = (env: Env, user: string) => env.VAULTS.get(env.VAULTS.idFromName(user))

const body = async <T>(req: Request, max: number): Promise<T | null> => { const t = await req.text(); if (t.length > max) return null; try { return JSON.parse(t) as T } catch { return null } }
const goodChange = (c: Change) => typeof c?.name === 'string' && /^[\w-]{43}$/.test(c.name) && Number.isSafeInteger(c.base) && c.base >= 0 && typeof c.blob === 'string' && c.blob.length > 0 && c.blob.length <= LIMITS.blob && /^[\w-]+$/.test(c.blob)
const key43 = (x: unknown): x is string => typeof x === 'string' && /^[\w-]{43}$/.test(x)
const goodVault = (x: unknown): Vault | null => { const v = x as Vault | null; return v?.v === 1 && [v.nonce, v.key].every(s => typeof s === 'string' && /^[\w-]{16,120}$/.test(s)) ? { v: 1, nonce: v.nonce, key: v.key } : null }
const account = (b: Partial<Account> | null): Account | null => { const vault = goodVault(b?.vault), rvault = goodVault(b?.rvault); return b && vault && rvault && key43(b.auth) && key43(b.rauth) ? { auth: b.auth, vault, rauth: b.rauth, rvault } : null }
const address = (x: unknown) => { const e = typeof x === 'string' ? x.trim().normalize('NFKC').toLowerCase() : ''; return e.length <= 254 && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(e) ? e : null }

/** Everything that works without being signed in: making an account, signing in, and getting back in with the recovery code. */
/** Where a try came from. One home or phone can use a whole block of IPv6 addresses, so those count as one. */
const place = (req: Request) => { const ip = req.headers.get('cf-connecting-ip') ?? 'none'; return ip.includes(':') ? ip.split(':').slice(0, 4).join(':') : ip }
const door = async (at: string, req: Request, url: URL, env: Env): Promise<Response | null> => {
  if (!['POST /api/signup', 'POST /api/signin', 'POST /api/recover', 'POST /api/reset'].includes(at)) return null
  if (env.TRIES && !(await env.TRIES.limit({ key: place(req) })).success) return fail(429, 'wait')
  const b = await body<Partial<Account> & { email: string; app?: boolean; label?: string; code?: string }>(req, 4000), email = address(b?.email); if (!b || !email) return fail(400, 'bad request')
  const user = await sha(`leftover/${email}`), v = vaultOf(env, user)
  const enter = async (more: object) => {
    const t = token(), app = b.app === true && !req.headers.get('origin'); await v.addDevice(await sha(t), app ? String(b.label || 'Android app') : deviceLabel(req.headers.get('user-agent') ?? ''), email)
    return json({ email, ...more, ...(app ? { token: `${user}.${t}` } : {}) }, 200, app ? {} : { 'set-cookie': cookie(url, 'lo_session', `${user}.${t}`, SESSION / 1000) })
  }
  if (at === 'POST /api/signup') { const a = account(b); return !a ? fail(400, 'bad request') : await v.signUp(a) ? enter({}) : fail(409, 'taken') }
  const way: Way = at === 'POST /api/signin' ? 'auth' : 'rauth', secret = at === 'POST /api/reset' ? b.code : b[way]; if (!key43(secret)) return fail(400, 'bad request')
  const next = at === 'POST /api/reset' ? account(b) : null; if (at === 'POST /api/reset' && !next) return fail(400, 'bad request')
  const r = await v.check(way, secret); if (r === 'wait') return fail(429, 'wait'); if (r === 'wrong') return fail(401, 'wrong')
  if (at === 'POST /api/recover') return json({ vault: r.vault })
  if (next) await v.change(next)
  return enter({ vault: next?.vault ?? r.vault })
}

export default {
  async fetch(req, env): Promise<Response> {
    const url = new URL(req.url), at = `${req.method} ${url.pathname}`
    if (!url.pathname.startsWith('/api/')) return env.ASSETS.fetch(req)
    // Anything that changes something must come from our own page (or the app, which sends no Origin and no cookie).
    const origin = req.headers.get('origin'), bearer = req.headers.get('authorization')?.match(/^Bearer (.+)$/)?.[1]
    if (origin && origin !== url.origin) return fail(403, 'wrong origin')
    if (req.method !== 'GET' && !bearer && req.headers.get('x-leftover') !== '1') return fail(403, 'wrong origin')
    const open = await door(at, req, url, env); if (open) return open

    const [user, secret] = (bearer ?? cookies(req).lo_session ?? '').split('.')
    if (!/^[\w-]{43}$/.test(user ?? '') || !secret) return fail(401, 'signed out')
    const v = vaultOf(env, user), me = await v.device(await sha(secret))
    if (!me) return fail(401, 'signed out')
    switch (at) {
      case 'GET /api/me': return json({ email: me.email, device: me.id })
      case 'GET /api/live': {
        if (req.headers.get('upgrade') !== 'websocket' || (!bearer && origin !== url.origin)) return fail(400, 'bad request')
        const h = new Headers(req.headers); h.set('x-device', me.id); h.delete('cookie'); h.delete('authorization'); return v.fetch(new Request(req.url, { headers: h }))
      }
      // The old password is asked for again, so a phone left open on a table can't be used to take the account.
      case 'POST /api/unlock': case 'PUT /api/password': {
        const b = await body<Partial<Account> & { was: string }>(req, 4000); if (!b || !key43(b.was)) return fail(400, 'bad request')
        const r = await v.check('auth', b.was); if (r === 'wait') return fail(429, 'wait'); if (r === 'wrong') return fail(403, 'wrong')
        if (at === 'POST /api/unlock') return json({ vault: r.vault })
        const vault = goodVault(b.vault), rvault = goodVault(b.rvault), one = key43(b.auth) && vault ? { auth: b.auth, vault } : key43(b.rauth) && rvault ? { rauth: b.rauth, rvault } : null
        if (!one) return fail(400, 'bad request'); await v.change(one, me.id); return json({})
      }
      case 'GET /api/sync': { const n = Number(url.searchParams.get('since') ?? 0); return Number.isSafeInteger(n) && n >= 0 ? json(await v.pull(n)) : fail(400, 'bad request') }
      case 'POST /api/sync': {
        const b = await body<{ changes: Change[] }>(req, LIMITS.batch * (LIMITS.blob + 200))
        if (!b || !Array.isArray(b.changes) || !b.changes.length || b.changes.length > LIMITS.batch || !b.changes.every(goodChange)) return fail(400, 'bad request')
        try { return json(await v.push(b.changes, me.id)) } catch (e) { return String(e).includes('full') ? fail(507, 'full') : fail(500, 'try again') }
      }
      case 'GET /api/devices': return json({ here: me.id, devices: await v.devices() })
      case 'POST /api/devices/remove': { const b = await body<{ id: string }>(req, 200); if (!b) return fail(400, 'bad request'); await v.dropDevice(String(b.id)); return json({}) }
      case 'POST /api/signout': await v.dropDevice(me.id); return json({}, 200, { 'set-cookie': cookie(url, 'lo_session', '', 0) })
      case 'POST /api/start-again': { const a = account(await body<Account>(req, 4000)); if (!a) return fail(400, 'bad request'); await v.startAgain(a, me.id); return json({}) }
      case 'DELETE /api/account': await v.forget(); return json({}, 200, { 'set-cookie': cookie(url, 'lo_session', '', 0) })
    }
    return fail(404, 'not found')
  },
} satisfies ExportedHandler<Env>
