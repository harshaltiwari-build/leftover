import { DurableObject } from 'cloudflare:workers'

export interface Env {
  ASSETS: Fetcher; VAULTS: DurableObjectNamespace<UserVault>
  GOOGLE_CLIENT_ID?: string; GOOGLE_CLIENT_SECRET?: string; SESSION_SECRET: string
  /** Local testing only: signs in without Google. Ignored unless the page itself is on this computer. */
  DEV_LOGIN?: string
}
type Change = { name: string; base: number; blob: string }
type Remote = { name: string; rev: number; blob: string }

const LIMITS = { blob: 12_000, batch: 200, rows: 60_000, bytes: 60_000_000, devices: 20 }
const DAY = 86_400_000, SESSION = 180 * DAY
const enc = new TextEncoder(), dec = new TextDecoder()
const b64 = (b: ArrayBuffer | Uint8Array) => btoa(String.fromCharCode(...new Uint8Array(b as ArrayBuffer))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
const unb64 = (s: string) => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0))
const token = (n = 32) => b64(crypto.getRandomValues(new Uint8Array(n)))
const sha = async (s: string) => b64(await crypto.subtle.digest('SHA-256', enc.encode(s)))
const hmacKey = (secret: string) => crypto.subtle.importKey('raw', enc.encode(secret), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign', 'verify'])
const sign = async (env: Env, use: string, s: string) => b64(await crypto.subtle.sign('HMAC', await hmacKey(env.SESSION_SECRET), enc.encode(`${use}\n${s}`)))
/** A small signed note that only this server can write, and that stops working at [until]. */
const note = async (env: Env, use: string, data: object, ms: number) => { const s = b64(enc.encode(JSON.stringify({ ...data, until: Date.now() + ms }))); return `${s}.${await sign(env, use, s)}` }
const readNote = async <T>(env: Env, use: string, text: string | null | undefined): Promise<T | null> => {
  const [s, sig] = (text ?? '').split('.'); if (!s || !sig) return null
  try {
    if (!await crypto.subtle.verify('HMAC', await hmacKey(env.SESSION_SECRET), unb64(sig), enc.encode(`${use}\n${s}`))) return null
    const o = JSON.parse(dec.decode(unb64(s))); return o.until > Date.now() ? o as T : null
  } catch { return null }
}

/** One person's synced copy. Everything in it is sealed on their device first; this only stores, numbers and hands back. */
export class UserVault extends DurableObject<Env> {
  private sql = this.ctx.storage.sql
  constructor(ctx: DurableObjectState, env: Env) { super(ctx, env); this.tables() }
  private tables() {
    this.sql.exec(`CREATE TABLE IF NOT EXISTS rows (name TEXT PRIMARY KEY, rev INTEGER NOT NULL, blob TEXT NOT NULL) WITHOUT ROWID;
      CREATE INDEX IF NOT EXISTS by_rev ON rows (rev);
      CREATE TABLE IF NOT EXISTS devices (hash TEXT PRIMARY KEY, id TEXT NOT NULL, label TEXT NOT NULL, email TEXT NOT NULL, made INTEGER NOT NULL, seen INTEGER NOT NULL);
      CREATE TABLE IF NOT EXISTS used (code TEXT PRIMARY KEY, until INTEGER NOT NULL);
      CREATE TABLE IF NOT EXISTS facts (k TEXT PRIMARY KEY, v TEXT NOT NULL);`)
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
    const d = this.sql.exec<{ id: string; email: string; seen: number }>('SELECT id, email, seen FROM devices WHERE hash = ?', hash).toArray()[0], now = Date.now()
    if (!d || d.seen < now - SESSION) return null
    if (d.seen < now - DAY / 4) this.sql.exec('UPDATE devices SET seen = ? WHERE hash = ?', now, hash)
    return { id: d.id, email: d.email }
  }
  async devices() { return this.sql.exec<{ id: string; label: string; made: number; seen: number }>('SELECT id, label, made, seen FROM devices ORDER BY seen DESC').toArray() }
  async dropDevice(id: string) { this.sql.exec('DELETE FROM devices WHERE id = ?', id); for (const ws of this.ctx.getWebSockets(id)) ws.close(4001, 'signed out') }
  /** True the first time a sign-in code is shown, false ever after. */
  async useCode(code: string, until: number) {
    this.sql.exec('DELETE FROM used WHERE until < ?', Date.now())
    if (this.sql.exec('SELECT 1 FROM used WHERE code = ?', code).toArray().length) return false
    this.sql.exec('INSERT INTO used (code, until) VALUES (?, ?)', code, until); return true
  }

  async vault() { const v = this.fact('vault'); return v ? { vault: JSON.parse(v), tag: await sha(v) } : null }
  /** The first passphrase needs [was] empty; a change must name the one it replaces, so two devices can't overwrite each other. */
  async setVault(v: object, was: string | null) {
    const now = this.fact('vault'); if ((now ? await sha(now) : null) !== was) return false
    this.setFact('vault', JSON.stringify(v)); return true
  }

  async pull(since: number) {
    const rows = this.sql.exec<Remote>('SELECT name, rev, blob FROM rows WHERE rev > ? ORDER BY rev LIMIT 501', since).toArray(), more = rows.length > 500
    if (more) rows.pop()
    return { rows, more, seq: more ? rows[rows.length - 1].rev : Math.max(since, this.seq), epoch: this.epoch() }
  }
  /** Changes when the synced copy is wiped, so a device never mistakes a fresh start for "nothing new". */
  private epoch() { let e = this.fact('epoch'); if (!e) this.setFact('epoch', e = token(9)); return e }
  async push(changes: Change[], from: string) {
    if (!this.fact('vault')) return { error: 'no passphrase yet' }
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
  /** Clears the synced records and passphrase but keeps you signed in: for a forgotten passphrase. */
  async wipe() { this.sql.exec("DELETE FROM rows; DELETE FROM facts;"); for (const ws of this.ctx.getWebSockets()) ws.close(4002, 'started again') }
  async forget() { for (const ws of this.ctx.getWebSockets()) ws.close(4001, 'signed out'); await this.ctx.storage.deleteAll(); this.tables() }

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
const go = (to: string, set: string[] = []) => { const h = new Headers({ location: to, 'cache-control': 'no-store', 'referrer-policy': 'no-referrer' }); for (const c of set) h.append('set-cookie', c); return new Response(null, { status: 302, headers: h }) }
const deviceLabel = (ua: string) => {
  const on = /iPhone/.test(ua) ? 'iPhone' : /iPad/.test(ua) ? 'iPad' : /Android/.test(ua) ? 'Android phone' : /Macintosh/.test(ua) ? 'Mac' : /Windows/.test(ua) ? 'Windows PC' : /CrOS/.test(ua) ? 'Chromebook' : /Linux/.test(ua) ? 'Linux computer' : 'Device'
  const by = /Edg\//.test(ua) ? 'Edge' : /Firefox\//.test(ua) ? 'Firefox' : /Chrome\//.test(ua) ? 'Chrome' : /Safari\//.test(ua) ? 'Safari' : ''
  return by ? `${on}, ${by}` : on
}
interface Flow { state: string; nonce: string; verifier: string; challenge?: string; until: number }
const APP_LINK = 'leftover://signed-in'

/** Signed in with Google (or, on this computer only, for testing): starts a session here, or sends the Android app a one-time code. */
const arrive = async (req: Request, url: URL, env: Env, sub: string, email: string, challenge?: string) => {
  const user = await sign(env, 'user', sub), clear = cookie(url, 'lo_flow', '', 0)
  if (challenge) return go(`${APP_LINK}?code=${encodeURIComponent(await note(env, 'app', { user, email, challenge, id: token(12) }, 120_000))}`, [clear])
  const t = token(); await vaultOf(env, user).addDevice(await sha(t), deviceLabel(req.headers.get('user-agent') ?? ''), email)
  return go('/?signed-in=1', [cookie(url, 'lo_session', `${user}.${t}`, SESSION / 1000), clear])
}
const vaultOf = (env: Env, user: string) => env.VAULTS.get(env.VAULTS.idFromName(user))

const start = async (url: URL, env: Env) => {
  const challenge = url.searchParams.get('challenge') ?? undefined
  if (challenge && !/^[\w-]{43}$/.test(challenge)) return fail(400, 'bad request')
  if (env.DEV_LOGIN && isLocal(url)) return go(`/api/auth/dev?as=${encodeURIComponent(url.searchParams.get('as') ?? 'tester')}${challenge ? `&challenge=${challenge}` : ''}`)
  if (!env.GOOGLE_CLIENT_ID || !env.GOOGLE_CLIENT_SECRET) return go('/?sign-in=off')
  const flow = { state: token(), nonce: token(), verifier: token(), challenge }
  const q = new URLSearchParams({ client_id: env.GOOGLE_CLIENT_ID, redirect_uri: `${url.origin}/api/auth/callback`, response_type: 'code', scope: 'openid email', state: flow.state, nonce: flow.nonce, code_challenge: await sha(flow.verifier), code_challenge_method: 'S256', prompt: 'select_account' })
  return go(`https://accounts.google.com/o/oauth2/v2/auth?${q}`, [cookie(url, 'lo_flow', await note(env, 'flow', flow, 600_000), 600)])
}
const callback = async (req: Request, url: URL, env: Env) => {
  const flow = await readNote<Flow>(env, 'flow', cookies(req).lo_flow), q = url.searchParams, no = () => go('/?sign-in=failed', [cookie(url, 'lo_flow', '', 0)])
  if (!flow || !q.get('code') || q.get('state') !== flow.state) return no()
  const r = await fetch('https://oauth2.googleapis.com/token', { method: 'POST', body: new URLSearchParams({ code: q.get('code')!, client_id: env.GOOGLE_CLIENT_ID!, client_secret: env.GOOGLE_CLIENT_SECRET!, redirect_uri: `${url.origin}/api/auth/callback`, grant_type: 'authorization_code', code_verifier: flow.verifier }) })
  if (!r.ok) return no()
  // Straight from Google over TLS, so the claims are checked and the signature needn't be (OpenID Connect Core 3.1.3.7).
  const c = JSON.parse(dec.decode(unb64(((await r.json()) as { id_token: string }).id_token.split('.')[1]))) as { iss: string; aud: string; exp: number; nonce: string; sub: string; email?: string }
  if (!/^(https:\/\/)?accounts\.google\.com$/.test(c.iss) || c.aud !== env.GOOGLE_CLIENT_ID || c.exp * 1000 < Date.now() || c.nonce !== flow.nonce || !c.sub) return no()
  return arrive(req, url, env, `google:${c.sub}`, c.email ?? '', flow.challenge)
}

const body = async <T>(req: Request, max: number): Promise<T | null> => { const t = await req.text(); if (t.length > max) return null; try { return JSON.parse(t) as T } catch { return null } }
const goodChange = (c: Change) => typeof c?.name === 'string' && /^[\w-]{43}$/.test(c.name) && Number.isSafeInteger(c.base) && c.base >= 0 && typeof c.blob === 'string' && c.blob.length > 0 && c.blob.length <= LIMITS.blob && /^[\w-]+$/.test(c.blob)

export default {
  async fetch(req, env): Promise<Response> {
    const url = new URL(req.url), at = `${req.method} ${url.pathname}`
    if (!url.pathname.startsWith('/api/')) return env.ASSETS.fetch(req)
    if (!env.SESSION_SECRET || env.SESSION_SECRET.length < 32) return fail(503, 'not set up yet')
    if (at === 'GET /api/auth/start') return start(url, env)
    if (at === 'GET /api/auth/callback') return callback(req, url, env)
    if (at === 'GET /api/auth/dev' && env.DEV_LOGIN && isLocal(url)) { const who = url.searchParams.get('as') ?? 'tester'; return arrive(req, url, env, `dev:${who}`, `${who}@example.test`, url.searchParams.get('challenge') ?? undefined) }

    // Anything that changes something must come from our own page (or the app, which sends no Origin and no cookie).
    const origin = req.headers.get('origin'), bearer = req.headers.get('authorization')?.match(/^Bearer (.+)$/)?.[1]
    if (origin && origin !== url.origin) return fail(403, 'wrong origin')
    if (req.method !== 'GET' && !bearer && req.headers.get('x-leftover') !== '1') return fail(403, 'wrong origin')
    if (at === 'POST /api/auth/app') {
      const b = await body<{ code: string; verifier: string; label?: string }>(req, 4000), n = await readNote<{ user: string; email: string; challenge: string; id: string; until: number }>(env, 'app', b?.code)
      if (!b || !n || await sha(String(b.verifier)) !== n.challenge || !await vaultOf(env, n.user).useCode(n.id, n.until)) return fail(401, 'sign in again')
      const t = token(); await vaultOf(env, n.user).addDevice(await sha(t), String(b.label || 'Android app'), n.email)
      return json({ token: `${n.user}.${t}`, email: n.email })
    }

    const [user, secret] = (bearer ?? cookies(req).lo_session ?? '').split('.')
    if (!/^[\w-]{43}$/.test(user ?? '') || !secret) return fail(401, 'signed out')
    const v = vaultOf(env, user), me = await v.device(await sha(secret))
    if (!me) return fail(401, 'signed out')
    switch (at) {
      case 'GET /api/me': return json({ email: me.email, device: me.id, vault: await v.vault() })
      case 'GET /api/live': {
        if (req.headers.get('upgrade') !== 'websocket' || (!bearer && origin !== url.origin)) return fail(400, 'bad request')
        const h = new Headers(req.headers); h.set('x-device', me.id); h.delete('cookie'); h.delete('authorization'); return v.fetch(new Request(req.url, { headers: h }))
      }
      case 'PUT /api/vault': {
        const b = await body<{ vault: Record<string, unknown>; was: string | null }>(req, 2000), x = b?.vault
        if (!b || !x || x.v !== 1 || !Number.isSafeInteger(x.iterations) || (x.iterations as number) < 100_000 || ![x.salt, x.nonce, x.key].every(s => typeof s === 'string' && /^[\w-]{16,120}$/.test(s))) return fail(400, 'bad request')
        return await v.setVault({ v: 1, iterations: x.iterations, salt: x.salt, nonce: x.nonce, key: x.key }, b.was ?? null) ? json(await v.vault()) : fail(409, 'changed on another device')
      }
      case 'GET /api/sync': { const n = Number(url.searchParams.get('since') ?? 0); return Number.isSafeInteger(n) && n >= 0 ? json(await v.pull(n)) : fail(400, 'bad request') }
      case 'POST /api/sync': {
        const b = await body<{ changes: Change[] }>(req, LIMITS.batch * (LIMITS.blob + 200))
        if (!b || !Array.isArray(b.changes) || !b.changes.length || b.changes.length > LIMITS.batch || !b.changes.every(goodChange)) return fail(400, 'bad request')
        try { const r = await v.push(b.changes, me.id); return 'error' in r ? fail(409, r.error!) : json(r) } catch (e) { return String(e).includes('full') ? fail(507, 'full') : fail(500, 'try again') }
      }
      case 'GET /api/devices': return json({ here: me.id, devices: await v.devices() })
      case 'POST /api/devices/remove': { const b = await body<{ id: string }>(req, 200); if (!b) return fail(400, 'bad request'); await v.dropDevice(String(b.id)); return json({}) }
      case 'POST /api/signout': await v.dropDevice(me.id); return json({}, 200, { 'set-cookie': cookie(url, 'lo_session', '', 0) })
      case 'POST /api/wipe': await v.wipe(); return json({})
      case 'DELETE /api/account': await v.forget(); return json({}, 200, { 'set-cookie': cookie(url, 'lo_session', '', 0) })
    }
    return fail(404, 'not found')
  },
} satisfies ExportedHandler<Env>
