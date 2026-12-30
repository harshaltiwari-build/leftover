import { changePassphrase, newVault, openVault, type Keys, type Vault } from '../core/crypto'
import { StartedAgain, sync, type Api, type Page, type Reply } from '../core/sync'
import type { Store } from '../core/store'

export type State = 'off' | 'needs-passphrase' | 'new-passphrase' | 'choose' | 'syncing' | 'synced' | 'offline' | 'signed-out' | 'error'
export interface View { state: State; email: string; last?: number; waiting: number; message?: string }
interface Me { email: string; device: string; vault: { vault: Vault; tag: string } | null }
export class Http extends Error { constructor(public status: number, message: string) { super(message) } }

const call = async <T>(path: string, method = 'GET', data?: unknown): Promise<T> => {
  const r = await fetch(path, { method, credentials: 'same-origin', headers: { 'x-leftover': '1', ...(data === undefined ? {} : { 'content-type': 'application/json' }) }, body: data === undefined ? undefined : JSON.stringify(data) })
  const o = await r.json().catch(() => ({})) as { error?: string }; if (!r.ok) throw new Http(r.status, o.error ?? 'Try again.'); return o as T
}
const api: Api = { pull: since => call<Page>(`/api/sync?since=${since}`), push: changes => call<Reply>('/api/sync', 'POST', { changes }) }

/** Signing in, the passphrase, and keeping this device and the synced copy the same without being asked. */
export class Account {
  private view: View = { state: 'off', email: '', waiting: 0 }
  private listeners = new Set<() => void>()
  private me?: Me; private running = false; private again = false; private socket?: WebSocket; private timer?: number; private retry = 2000
  constructor(private store: Store) {}
  subscribe = (f: () => void) => { this.listeners.add(f); return () => { this.listeners.delete(f) } }
  snapshot = () => this.view
  private set(v: Partial<View>) { this.view = { ...this.view, waiting: this.store.waiting, message: undefined, ...v }; this.listeners.forEach(f => f()) }
  private get keys() { return this.store.fact<Keys>('keys') }

  async begin() {
    this.store.onChange = () => { if (this.keys) { this.set({}); this.soon(700) } }
    addEventListener('online', () => this.soon(0)); addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') this.soon(0) })
    setInterval(() => { if (document.visibilityState === 'visible' && this.socket?.readyState !== WebSocket.OPEN) this.soon(0) }, 60_000)
    const signedIn = this.store.fact<string>('email')
    if (this.keys) { this.set({ state: 'syncing', email: signedIn ?? '', last: this.store.fact('last') }); this.soon(0) }
    else if (signedIn != null || new URLSearchParams(location.search).has('signed-in')) await this.look()
  }
  signIn() { location.href = '/api/auth/start' }
  /** After signing in: is there a passphrase to enter, or one to make? */
  async look() {
    try {
      this.me = await call<Me>('/api/me'); await this.store.setFacts({ email: this.me.email })
      this.set({ state: this.me.vault ? 'needs-passphrase' : 'new-passphrase', email: this.me.email })
    } catch (e) { this.set({ state: e instanceof Http && e.status === 401 ? 'off' : 'offline' }) }
  }
  async makePassphrase(p: string) {
    const { vault, keys } = await newVault(p)
    try { await call('/api/vault', 'PUT', { vault, was: null }) } catch (e) { if (e instanceof Http && e.status === 409) { await this.look(); throw new Error('Another device just set a passphrase. Enter that one.') } throw e }
    await this.join(keys)
  }
  /** Throws WrongPassphrase. If this device and the synced copy both have records, asks what to do before mixing them. */
  async enterPassphrase(p: string) {
    if (!this.me?.vault) { await this.look(); if (!this.me?.vault) return }
    const keys = await openVault(this.me.vault.vault, p), there = await api.pull(0)
    if (this.store.hasData && there.rows.length) { this.pending = keys; this.set({ state: 'choose' }); return }
    await this.join(keys)
  }
  private pending?: Keys
  /** [keep]: put this device's records in with the synced ones. Otherwise this device takes the synced copy as it is. */
  async choose(keep: boolean) { const keys = this.pending!; if (!keep) await this.store.empty({ email: this.view.email }); this.pending = undefined; await this.join(keys) }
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
      if (e instanceof StartedAgain) { await this.store.setFacts({ keys: undefined, epoch: undefined }); this.socket?.close(); await this.look() }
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
  async newPassphrase(old: string, next: string) { const me = await call<Me>('/api/me'); if (!me.vault) throw new Error('There’s no passphrase yet.'); await call('/api/vault', 'PUT', { vault: await changePassphrase(me.vault.vault, old, next), was: me.vault.tag }) }
  /** For a forgotten passphrase: clears the synced copy, then this device's records become the new one. */
  async startAgain(p: string) { await call('/api/wipe', 'POST', {}); await this.store.setFacts({ keys: undefined, epoch: undefined }); await this.makePassphrase(p) }
  /** Everything stays on this device; it just stops syncing. */
  async signOut() { await call('/api/signout', 'POST', {}).catch(() => {}); await this.stop() }
  async deleteSynced() { await call('/api/account', 'DELETE'); await this.stop() }
  private async stop() { clearTimeout(this.timer); await this.store.setFacts({ keys: undefined, epoch: undefined, seq: undefined, email: undefined, last: undefined }); this.socket?.close(); this.set({ state: 'off', email: '', last: undefined }) }
}
