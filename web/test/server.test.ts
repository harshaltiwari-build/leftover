import { beforeAll, describe, expect, it } from 'vitest'
import { keysOf, lock, lockOf, newAccount, newCode, unlock, type Keys, type Vault } from '../src/core/crypto'
import { entry } from '../src/core/ops'
import { memoryDisk, Store } from '../src/core/store'
import { StartedAgain, sync, type Api } from '../src/core/sync'

/** Against the real server: `npm run dev` in one window, then `SERVER=http://localhost:8799 npm test`. */
declare const process: { env: Record<string, string | undefined> }
const at = process.env.SERVER ?? ''
const ME = `test-${Date.now().toString(36)}@example.test`
class Device {
  store = new Store(memoryDisk()); keys!: Keys; auth: Record<string, string> = {}; saw = ''
  constructor(readonly label: string) {}
  async call<T>(path: string, method = 'GET', data?: unknown): Promise<T> {
    const r = await fetch(at + path, { method, headers: { 'x-leftover': '1', 'content-type': 'application/json', ...this.auth }, body: data === undefined ? undefined : JSON.stringify(data) }), text = await r.text(); this.saw += text
    if (!r.ok) throw new Error(`${r.status} ${text}`); return JSON.parse(text)
  }
  api: Api = { pull: s => this.call(`/api/sync?since=${s}`), push: changes => this.call('/api/sync', 'POST', { changes }) }
  /** The way the Android app signs in: with a key of its own instead of a cookie. */
  async signIn(password: string) {
    const l = await lockOf(ME, password), { vault, token } = await this.call<{ vault: Vault; token: string }>('/api/signin', 'POST', { email: ME, auth: l.auth, app: true, label: this.label })
    this.auth = { authorization: `Bearer ${token}` }; return keysOf(await unlock(vault, l))
  }
  async join(keys: Keys) { this.keys = keys; const p = await this.api.pull(0); await this.store.rejoin(p.epoch, p.rows.length > 0); await this.sync() }
  sync = () => sync(this.store, this.api, this.keys)
  names = () => this.store.book.transactions.map(t => `${t.merchant} ${t.amount / 100}`).sort()
  add = (merchant: string, rupees: number) => { const t = entry({ type: 'EXPENSE', amount: rupees * 100, accountId: 'a', merchant }); return this.store.write(['transactions', t]).then(() => t) }
}
describe.skipIf(!at)('the real server', () => {
  const a = new Device('Phone'), b = new Device('Mac'), PASS = 'four plain test words'; let code = ''
  beforeAll(async () => { await a.store.open(); await b.store.open(); })
  it('makes one account per address and gives the web page a cookie, never the key', async () => {
    const made = await newAccount(ME, PASS); code = made.code; a.keys = made.keys
    const { token } = await a.call<{ token: string }>('/api/signup', 'POST', { email: ME, ...made.account, app: true, label: 'Phone' }); a.auth = { authorization: `Bearer ${token}` }
    await expect(b.call('/api/signup', 'POST', { email: ME.toUpperCase(), ...made.account })).rejects.toThrow('409')
    const r = await fetch(`${at}/api/signin`, { method: 'POST', headers: { 'x-leftover': '1', origin: at }, body: JSON.stringify({ email: ME, auth: made.account.auth, app: true }) })
    expect(await r.text()).not.toContain('token'); expect(r.headers.get('set-cookie')).toMatch(/HttpOnly; SameSite=Lax/)
    for (const email of ['', 'nope', 'a b@c.d', 'x@y']) await expect(b.call('/api/signup', 'POST', { email, ...made.account })).rejects.toThrow('400')
  })
  it('refuses anyone not signed in, and pages of other sites', async () => {
    expect((await fetch(`${at}/api/sync?since=0`)).status).toBe(401)
    expect((await fetch(`${at}/api/sync`, { method: 'POST', headers: { ...a.auth, origin: 'https://evil.example', 'x-leftover': '1' }, body: '{}' })).status).toBe(403)
    expect((await fetch(`${at}/api/signin`, { method: 'POST', body: '{}' })).status).toBe(403)
    expect((await fetch(`${at}/api/me`, { headers: { authorization: `Bearer ${'x'.repeat(43)}.${'y'.repeat(43)}` } })).status).toBe(401)
  })
  it('shares entries once both are signed in', async () => {
    await a.add('Secret Chai Stall', 20); await a.join(a.keys)
    await expect(b.signIn('wrong words here')).rejects.toThrow('401'); await b.join(await b.signIn(PASS)); expect(b.names()).toEqual(['Secret Chai Stall 20'])
  })
  it('never holds anything readable', () => { for (const s of ['Secret', 'Chai', 'transactions', 'EXPENSE', 'merchant', PASS, code]) expect(a.saw + b.saw).not.toContain(s) })
  it('brings together what both did offline; the later edit wins', async () => {
    const [t] = a.store.book.transactions; await a.add('Auto', 120); await b.add('Zepto', 640)
    await a.store.write(['transactions', { ...t, amount: 2500 }]); await new Promise(r => setTimeout(r, 15)); await b.store.write(['transactions', { ...t, amount: 3000 }])
    await b.sync(); await a.sync(); await b.sync(); expect(a.names()).toEqual(['Auto 120', 'Secret Chai Stall 30', 'Zepto 640']); expect(b.names()).toEqual(a.names())
  })
  it('deletes everywhere, and undo brings it back', async () => {
    const t = a.store.book.transactions.find(x => x.merchant === 'Auto')!, undo = await a.store.write(['transactions', t.id, null]); await a.sync(); await b.sync(); expect(b.names()).toHaveLength(2)
    await undo(); await a.sync(); await b.sync(); expect(b.names()).toHaveLength(3)
  })
  it('carries thousands of entries', async () => {
    await a.store.write(...Array.from({ length: 2500 }, (_, i) => ['transactions', entry({ type: 'EXPENSE', amount: 100 + i, accountId: 'a', merchant: `Bulk ${i}` })] as ['transactions', ReturnType<typeof entry>]))
    await a.sync(); await b.sync(); expect(b.store.book.transactions).toHaveLength(2503); expect(b.names()).toEqual(a.names()); expect(a.store.waiting + b.store.waiting).toBe(0)
  }, 60_000)
  it('asks for the old password to change it, and then everyone else has to sign in again', async () => {
    const old = await lockOf(ME, PASS), next = await lockOf(ME, 'brand new test words'), { vault } = await a.call<{ vault: Vault }>('/api/unlock', 'POST', { was: old.auth }), locked = await lock(await unlock(vault, old), next)
    await expect(a.call('/api/password', 'PUT', { was: next.auth, auth: next.auth, vault: locked })).rejects.toThrow('403')
    await a.call('/api/password', 'PUT', { was: old.auth, auth: next.auth, vault: locked }); await a.add('After change', 5); await a.sync()
    await expect(b.sync()).rejects.toThrow('401'); await expect(b.signIn(PASS)).rejects.toThrow('401'); b.keys = await b.signIn('brand new test words'); await b.sync(); expect(b.names()).toContain('After change 5')
  })
  it('gets back in with the recovery code, once', async () => {
    const old = await lockOf(ME, code, 'recovery'), { vault } = await a.call<{ vault: Vault }>('/api/recover', 'POST', { email: ME, rauth: old.auth }), raw = await unlock(vault, old)
    const p = await lockOf(ME, 'recovered test words'), next = newCode(), r = await lockOf(ME, next, 'recovery')
    await a.call('/api/reset', 'POST', { email: ME, code: old.auth, auth: p.auth, vault: await lock(raw, p), rauth: r.auth, rvault: await lock(raw, r) })
    await expect(a.call('/api/recover', 'POST', { email: ME, rauth: old.auth })).rejects.toThrow('401'); a.keys = await a.signIn('recovered test words'); b.keys = await b.signIn('recovered test words'); await a.sync(); await b.sync(); expect(b.names()).toEqual(a.names())
  })
  it('shuts out a removed device at once', async () => {
    const c = new Device('Old phone'); await c.signIn('recovered test words'); const { devices } = await a.call<{ devices: { id: string; label: string }[] }>('/api/devices'), old = devices.find(d => d.label === 'Old phone')!
    await a.call('/api/devices/remove', 'POST', { id: old.id }); await expect(c.call('/api/me')).rejects.toThrow('401')
  })
  it('starts again from a device that is still in, losing nothing', async () => {
    const { account, keys } = await newAccount(ME, 'another fresh start'); await a.call('/api/start-again', 'POST', account); await expect(a.sync()).rejects.toThrow(StartedAgain); await a.join(keys)
    await expect(b.sync()).rejects.toThrow('401'); await b.join(await b.signIn('another fresh start')); expect(b.store.book.transactions).toHaveLength(2504); expect(b.names()).toEqual(a.names())
  }, 60_000)
  it('pauses guessing after ten wrong passwords, while devices already in carry on', async () => {
    for (let i = 0; i < 10; i++) await expect(b.call('/api/signin', 'POST', { email: ME, auth: 'x'.repeat(43) })).rejects.toThrow('401')
    await expect(b.signIn('another fresh start')).rejects.toThrow('429'); await a.sync()
  })
  it('deletes the account and everything in it', async () => { await a.call('/api/account', 'DELETE'); await expect(a.call('/api/me')).rejects.toThrow('401'); await expect(b.call('/api/sync?since=0')).rejects.toThrow('401'); await expect(b.signIn('another fresh start')).rejects.toThrow('401') })
})
