import { keysOf, lock, lockOf, newAccount, newCode, tidyEmail, unlock, WrongPassword, type Keys, type Vault } from '../core/crypto'
import { StartedAgain, sync, type Api, type Page, type Reply } from '../core/sync'
import type { Store } from '../core/store'

export type State = 'off' | 'choose' | 'syncing' | 'synced' | 'offline' | 'signed-out' | 'error'
export interface View { state: State; email: string; last?: number; waiting: number; message?: string }
export class Http extends Error { constructor(public status: number, message: string) { super(message) } }

const call = async <T>(path: string, method = 'GET', data?: unknown): Promise<T> => {
  const r = await fetch(path, { method, credentials: 'same-origin', headers: { 'x-leftover': '1', ...(data === undefined ? {} : { 'content-type': 'application/json' }) }, body: data === undefined ? undefined : JSON.stringify(data) })
  const o = await r.json().catch(() => ({})) as { error?: string }; if (!r.ok) throw new Http(r.status, o.error ?? 'Try again.'); return o as T
}
const api: Api = { pull: since => call<Page>(`/api/sync?since=${since}`), push: changes => call<Reply>('/api/sync', 'POST', { changes }) }

/** What went wrong, in words to show. */
const say = (e: unknown): never => {
  if (e instanceof Http) throw new Error(e.status === 429 ? 'Too many tries. Wait 15 minutes, then try again.' : e.status === 409 ? 'There’s already an account with this email. Sign in instead.' : e.status === 401 || e.status === 403 ? 'That email and password don’t match.' : 'The sync service didn’t answer properly. Try again.')
  throw e
}

/** Signing in, and keeping this device and the synced copy the same without being asked. */
export class Account {
  private view: View = { state: 'off', email: '', waiting: 0 }
  private listeners = new Set<() => void>()
  private running = false; private again = false; private socket?: WebSocket; private timer?: number; private retry = 2000
  constructor(private store: Store) {}
  subscribe = (f: () => void) => { this.listeners.add(f); return () => { this.listeners.delete(f) } }
  snapshot = () => this.view
  private set(v: Partial<View>) { this.view = { ...this.view, waiting: this.store.waiting, message: undefined, ...v }; this.listeners.forEach(f => f()) }
  private get keys() { return this.store.fact<Keys>('keys') }

  async begin() {
    this.store.onChange = () => { if (this.keys) { this.set({}); this.soon(700) } }
    addEventListener('online', () => this.soon(0)); addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') this.soon(0) })
    setInterval(() => { if (document.visibilityState === 'visible' && this.socket?.readyState !== WebSocket.OPEN) this.soon(0) }, 60_000)
    if (this.keys) { this.set({ state: 'syncing', email: this.store.fact('email') ?? '', last: this.store.fact('last') }); this.soon(0) }
  }
  /** Makes an account. Returns the recovery code, shown once: it's the only way back in if the password is forgotten everywhere. */
  async create(email: string, password: string) {
    const { account, code, keys } = await newAccount(email, password); await call('/api/signup', 'POST', { email: tidyEmail(email), ...account }).catch(say)
    await this.arrive(tidyEmail(email), keys); return code
  }
  async signIn(email: string, password: string) {
    const l = await lockOf(email, password), { vault } = await call<{ vault: Vault }>('/api/signin', 'POST', { email: tidyEmail(email), auth: l.auth }).catch(say) as { vault: Vault }
    const raw = await unlock(vault, l), keys = await keysOf(raw); raw.fill(0); await this.arrive(tidyEmail(email), keys)
  }
  /** With the recovery code: sets a new password and gives a new code, since this one is used up. */
  async recover(email: string, code: string, password: string) {
    const old = await lockOf(email, code, 'recovery'), wrong = (e: unknown) => { if (e instanceof Http && e.status === 401) throw new Error('That email and recovery code don’t match.'); return say(e) }
    const { vault } = await call<{ vault: Vault }>('/api/recover', 'POST', { email: tidyEmail(email), rauth: old.auth }).catch(wrong) as { vault: Vault }
    const raw = await unlock(vault, old), next = newCode(), [p, r] = await Promise.all([lockOf(email, password), lockOf(email, next, 'recovery')])
    await call('/api/reset', 'POST', { email: tidyEmail(email), code: old.auth, auth: p.auth, vault: await lock(raw, p), rauth: r.auth, rvault: await lock(raw, r) }).catch(wrong)
    const keys = await keysOf(raw); raw.fill(0); await this.arrive(tidyEmail(email), keys); return next
  }
  /** Signed in. If this device and the synced copy both have records of their own, asks before mixing them. */
  private async arrive(email: string, keys: Keys) {
    const there = await api.pull(0), was = this.store.fact<string>('email') ?? this.store.fact<string>('was')
    await this.store.setFacts({ email, was: undefined })
    if (was === email && this.store.epoch() === there.epoch) { await this.store.setFacts({ keys }); this.set({ state: 'syncing', email }); void this.run(); return }
    if (this.store.hasData && there.rows.length && was !== email) { this.pending = keys; this.set({ state: 'choose', email }); return }
    this.set({ email }); await this.join(keys)
  }
  private pending?: Keys
  /** [keep]: put this device's records in with the synced ones. Otherwise this device takes the synced copy as it is. */
  async choose(keep: boolean) { const keys = this.pending; if (!keys) return; if (!keep) await this.store.empty({ email: this.view.email }); this.pending = undefined; await this.join(keys) }
  private async join(keys: Keys) { const { epoch, rows } = await api.pull(0); await this.store.rejoin(epoch, rows.length > 0); await this.store.setFacts({ keys }); this.set({ state: 'syncing' }); await this.run() }

  soon(ms: number) { if (!this.keys) return; clearTimeout(this.timer); this.timer = setTimeout(() => void this.run(), ms) as unknown as number }
  async run() {
    if (!this.keys) return
    if (this.running) { this.again = true; return }
    this.running = true; this.again = false; if (this.view.state !== 'synced' || this.store.waiting) this.set({ state: 'syncing' })
    try {
      // One tab at a time, so two open tabs don't send the same change twice.
      const work = () => sync(this.store, api, this.keys!)
      await (navigator.locks ? navigator.locks.request('leftover-sync', work) : work())
      const last = Date.now(); await this.store.setFacts({ last }); this.retry = 2000; this.set({ state: 'synced', last }); this.listen()
    } catch (e) {
      if (e instanceof StartedAgain) { await this.store.setFacts({ keys: undefined, epoch: undefined }); this.socket?.close(); this.set({ state: 'signed-out' }) }
      else if (e instanceof Http && e.status === 401) { this.socket?.close(); this.set({ state: 'signed-out' }) }
      else if (e instanceof Http && e.status === 507) this.set({ state: 'error', message: 'Your synced copy is full. New entries stay on this device.' })
      else { this.set({ state: navigator.onLine && !(e instanceof TypeError) ? 'error' : 'offline', message: e instanceof Http ? 'The sync service didn’t answer properly.' : undefined }); this.soon(this.retry = Math.min(this.retry * 2, 300_000)) }
    } finally { this.running = false; if (this.again) this.soon(100) }
  }
  /** Hears about changes from other devices as they happen. */
  private listen() {
    if (this.socket && this.socket.readyState <= WebSocket.OPEN) return
    const ws = this.socket = new WebSocket(`${location.origin.replace('http', 'ws')}/api/live`); let beat: number | undefined
    ws.onopen = () => { beat = setInterval(() => ws.send('ping'), 45_000) as unknown as number }
    ws.onmessage = e => { if (e.data !== 'pong' && Number(e.data) > this.store.seq()) this.soon(0) }
    ws.onclose = e => { clearInterval(beat); if (this.keys && document.visibilityState === 'visible') this.soon(e.code >= 4000 ? 0 : 5000) }
  }

  devices = () => call<{ here: string; devices: { id: string; label: string; made: number; seen: number }[] }>('/api/devices')
  removeDevice = (id: string) => call('/api/devices/remove', 'POST', { id })
  /** Asks for the password again, then opens the data key just long enough to lock it another way. */
  private async relock(password: string, make: (raw: Uint8Array<ArrayBuffer>, was: string) => Promise<void>) {
    const l = await lockOf(this.view.email, password), { vault } = await call<{ vault: Vault }>('/api/unlock', 'POST', { was: l.auth }).catch(e => { if (e instanceof Http && e.status === 403) throw new WrongPassword(); return say(e) }) as { vault: Vault }
    const raw = await unlock(vault, l); try { await make(raw, l.auth) } finally { raw.fill(0) }
  }
  newPassword = (old: string, next: string) => this.relock(old, async (raw, was) => { const p = await lockOf(this.view.email, next); await call('/api/password', 'PUT', { was, auth: p.auth, vault: await lock(raw, p) }).catch(say) })
  async newRecoveryCode(password: string) { const code = newCode(); await this.relock(password, async (raw, was) => { const r = await lockOf(this.view.email, code, 'recovery'); await call('/api/password', 'PUT', { was, rauth: r.auth, rvault: await lock(raw, r) }).catch(say) }); return code }
  /** For a forgotten password, on a device that's still in: this device's records become the synced copy, under the new password. */
  async startAgain(password: string) { const { account, code, keys } = await newAccount(this.view.email, password); await call('/api/start-again', 'POST', account).catch(say); await this.store.setFacts({ keys: undefined }); await this.join(keys); return code }
  /** Everything stays on this device; it just stops syncing. */
  async signOut() { await call('/api/signout', 'POST', {}).catch(() => {}); await this.stop() }
  async deleteSynced() { await call('/api/account', 'DELETE'); await this.stop(true) }
  private async stop(gone = false) { clearTimeout(this.timer); await this.store.setFacts({ keys: undefined, was: gone ? undefined : this.view.email, ...(gone ? { epoch: undefined, seq: undefined } : {}), email: undefined, last: undefined }); this.socket?.close(); this.set({ state: 'off', email: '', last: undefined }) }
}
