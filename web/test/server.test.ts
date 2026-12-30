import { beforeAll, describe, expect, it } from 'vitest'
import { changePassphrase, newVault, openVault, WrongPassphrase, type Keys, type Vault } from '../src/core/crypto'
import { entry } from '../src/core/ops'
import { memoryDisk, Store } from '../src/core/store'
import { StartedAgain, sync, type Api } from '../src/core/sync'

/** Against the real server: `npm run dev` in one window, then `SERVER=http://localhost:8799 npm test`. */
declare const process: { env: Record<string, string | undefined> }
const text64 = (b: Uint8Array) => btoa(String.fromCharCode(...b)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
const at = process.env.SERVER ?? ''
const who = `test-${Date.now().toString(36)}`
class Device {
  store = new Store(memoryDisk()); keys!: Keys; auth: Record<string, string> = {}; saw = ''
  constructor(readonly label: string) {}
  async call<T>(path: string, method = 'GET', data?: unknown): Promise<T> {
    const r = await fetch(at + path, { method, headers: { 'x-leftover': '1', 'content-type': 'application/json', ...this.auth }, body: data === undefined ? undefined : JSON.stringify(data) }), text = await r.text(); this.saw += text
    if (!r.ok) throw new Error(`${r.status} ${text}`); return JSON.parse(text)
  }
  api: Api = { pull: s => this.call(`/api/sync?since=${s}`), push: changes => this.call('/api/sync', 'POST', { changes }) }
  /** The way the Android app signs in: through the browser, back with a one-time code, exchanged for its own key. */
  async signIn() {
    const verifier = text64(crypto.getRandomValues(new Uint8Array(32))), challenge = text64(new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier))))
    const r = await fetch(`${at}/api/auth/dev?as=${who}&challenge=${challenge}`, { redirect: 'manual' }), to = r.headers.get('location')!; expect(to).toMatch(/^leftover:\/\/signed-in\?code=/)
    const code = new URL(to).searchParams.get('code')!, bad = await fetch(`${at}/api/auth/app`, { method: 'POST', headers: { 'x-leftover': '1' }, body: JSON.stringify({ code, verifier: 'someone else' }) }); expect(bad.status).toBe(401)
    const { token } = await this.call<{ token: string }>('/api/auth/app', 'POST', { code, verifier, label: this.label }); this.auth = { authorization: `Bearer ${token}` }
    await expect(this.call('/api/auth/app', 'POST', { code, verifier })).rejects.toThrow('401')
  }
  vault = async () => (await this.call<{ vault: { vault: Vault; tag: string } | null }>('/api/me')).vault
  async join(keys: Keys) { this.keys = keys; const p = await this.api.pull(0); await this.store.rejoin(p.epoch, p.rows.length > 0); await this.sync() }
  sync = () => sync(this.store, this.api, this.keys)
  names = () => this.store.book.transactions.map(t => `${t.merchant} ${t.amount / 100}`).sort()
  add = (merchant: string, rupees: number) => { const t = entry({ type: 'EXPENSE', amount: rupees * 100, accountId: 'a', merchant }); return this.store.write(['transactions', t]).then(() => t) }
}
describe.skipIf(!at)('the real server', () => {
  const a = new Device('Phone'), b = new Device('Mac'), PASS = 'four plain test words'
  beforeAll(async () => { await a.store.open(); await b.store.open(); await a.signIn(); await b.signIn() })
  it('refuses anyone not signed in, and pages of other sites', async () => {
    expect((await fetch(`${at}/api/sync?since=0`)).status).toBe(401)
    expect((await fetch(`${at}/api/sync`, { method: 'POST', headers: { ...a.auth, origin: 'https://evil.example', 'x-leftover': '1' }, body: '{}' })).status).toBe(403)
    expect((await fetch(`${at}/api/me`, { headers: { authorization: `Bearer ${'x'.repeat(43)}.${'y'.repeat(43)}` } })).status).toBe(401)
  })
  it('shares entries once both know the passphrase', async () => {
    const { vault, keys } = await newVault(PASS); await a.call('/api/vault', 'PUT', { vault, was: null })
    await expect(b.call('/api/vault', 'PUT', { vault, was: null })).rejects.toThrow('409')
    await a.add('Secret Chai Stall', 20); await a.join(keys)
    await expect(openVault((await b.vault())!.vault, 'wrong')).rejects.toThrow(WrongPassphrase)
    await b.join(await openVault((await b.vault())!.vault, PASS)); expect(b.names()).toEqual(['Secret Chai Stall 20'])
  })
  it('never holds anything readable', () => { for (const s of ['Secret', 'Chai', 'transactions', 'EXPENSE', 'merchant', PASS]) expect(a.saw + b.saw).not.toContain(s) })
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
  it('changes the passphrase without stopping anyone', async () => {
    const v = (await a.vault())!; await a.call('/api/vault', 'PUT', { vault: await changePassphrase(v.vault, PASS, 'brand new test words'), was: v.tag }); await a.add('After change', 5); await a.sync(); await b.sync(); expect(b.names()).toContain('After change 5')
    await expect(openVault((await b.vault())!.vault, PASS)).rejects.toThrow(WrongPassphrase); await openVault((await b.vault())!.vault, 'brand new test words')
  })
  it('shuts out a removed device at once', async () => {
    const c = new Device('Old phone'); await c.signIn(); const { devices } = await a.call<{ devices: { id: string; label: string }[] }>('/api/devices'), old = devices.find(d => d.label === 'Old phone')!
    await a.call('/api/devices/remove', 'POST', { id: old.id }); await expect(c.call('/api/me')).rejects.toThrow('401')
  })
  it('starts again after a forgotten passphrase, losing nothing on the devices', async () => {
    await a.call('/api/wipe', 'POST', {}); await expect(b.sync()).rejects.toThrow(StartedAgain); expect(b.store.book.transactions).toHaveLength(2504)
    const { vault, keys } = await newVault('another fresh start'); await a.call('/api/vault', 'PUT', { vault, was: null }); await a.join(keys); await b.join(await openVault((await b.vault())!.vault, 'another fresh start')); expect(b.store.book.transactions).toHaveLength(2504)
  }, 60_000)
  it('deletes the account and everything in it', async () => { await a.call('/api/account', 'DELETE'); await expect(a.call('/api/me')).rejects.toThrow('401'); await expect(b.call('/api/sync?since=0')).rejects.toThrow('401') })
})
