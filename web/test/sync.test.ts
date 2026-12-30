import { describe, expect, it } from 'vitest'
import { keysOf, lock, lockOf, nameOf, newAccount, open, seal, unlock, WrongPassword, type Vault } from '../src/core/crypto'
import { StartedAgain, sync, type Api, type Change, type Remote } from '../src/core/sync'
import { memoryDisk, Store } from '../src/core/store'
import type { Tx } from '../src/core/types'

/** The server's rules (worker/index.ts), in memory. */
const server = () => {
  const rows = new Map<string, Remote>(); let seq = 0, epoch = 'one', size = 500; const calls = { hold: undefined as undefined | (() => Promise<void>) }
  const api: Api = {
    pull: async since => { const all = [...rows.values()].filter(r => r.rev > since).sort((a, b) => a.rev - b.rev), page = all.slice(0, size), more = all.length > size; return { rows: page, more, seq: more ? page[page.length - 1].rev : Math.max(since, seq), epoch } },
    push: async (changes: Change[]) => {
      const done = [], clash: Remote[] = []
      for (const c of changes) { const now = rows.get(c.name); if (now && now.rev !== c.base) { clash.push(now); continue } rows.set(c.name, { name: c.name, rev: ++seq, blob: c.blob }); done.push({ name: c.name, rev: seq }) }
      await calls.hold?.(); return { seq, done, clash, epoch }
    },
  }
  return { api, rows, calls, page: (n: number) => { size = n }, wipe: () => { rows.clear(); seq = 0; epoch = 'two' } }
}
const tx = (id: string, amount: number, merchant = 'Chai'): Tx => ({ id, type: 'EXPENSE', amount, accountId: 'a', merchant, note: '', occurredAt: 1, source: 'MANUAL', createdAt: 1 })
const quick = 1000, ME = 'Asha@Example.test'
const enter = async (v: Vault, password: string) => keysOf(await unlock(v, await lockOf(' asha@example.TEST ', password, 'password', quick)))
const pair = async () => {
  const { keys } = await newAccount(ME, 'correct horse battery', quick), s = server(); let now = 1000; const tick = () => now
  const a = await new Store(memoryDisk(), tick).open(), b = await new Store(memoryDisk(), tick).open()
  return { keys, s, a, b, at: (n: number) => { now = n }, both: async () => { await sync(a, s.api, keys); await sync(b, s.api, keys); await sync(a, s.api, keys) } }
}
const amounts = (s: Store) => Object.fromEntries(s.book.transactions.map(t => [t.id, t.amount]).sort())

describe('locking', () => {
  it('opens with the password and no other, however the address is typed', async () => {
    const { account, keys } = await newAccount(ME, 'चाय and samosa', quick), again = await enter(account.vault, 'चाय and samosa'), name = await nameOf(keys, 'transactions', '1')
    expect(await nameOf(again, 'transactions', '1')).toBe(name)
    expect(await open(again, name, await seal(keys, name, { a: '₹' }))).toEqual({ a: '₹' })
    await expect(enter(account.vault, 'chai and samosa')).rejects.toBeInstanceOf(WrongPassword)
  })
  it('opens with the recovery code, typed carelessly, and keeps the same data under a new password', async () => {
    const { account, code, keys } = await newAccount(ME, 'old one here', quick), r = await lockOf(ME, code.toLowerCase().replaceAll('-', ' ').replaceAll('0', 'o').replaceAll('1', 'l'), 'recovery', quick)
    expect(code).toMatch(/^([0-9A-HJKMNP-TV-Z]{5}-){4}[0-9A-HJKMNP-TV-Z]{5}$/); expect(r.auth).toBe(account.rauth)
    const next = await lock(await unlock(account.rvault, r), await lockOf(ME, 'new one here', 'password', quick)), name = await nameOf(keys, 'bills', 'x')
    await expect(enter(next, 'old one here')).rejects.toBeInstanceOf(WrongPassword); expect(await open(await enter(next, 'new one here'), name, await seal(keys, name, 7))).toBe(7)
  })
  it('gives the server nothing that opens the key', async () => {
    const { account } = await newAccount(ME, 'something long', quick); await expect(enter(account.vault, account.auth)).rejects.toThrow()
    expect(new Set([account.auth, account.rauth, account.vault.key, account.rvault.key]).size).toBe(4)
  })
  // The same numbers are in the Android app's test, so both always work a password out the same way.
  it('works a password out the same way everywhere', async () => {
    const l = await lockOf('Asha@Example.test', 'नमस्ते chai 42'), k = await keysOf(new Uint8Array(32).map((_, i) => i)); expect([l.auth, await nameOf(k, 'bills', 'x')]).toMatchInlineSnapshot(`
      [
        "SGasle6Hh3DiT-03ZYsJpxgWjd4BzzhEsDpu288GRTg",
        "Aek4m7jAnd5oOasFa2-jdwMevlzJCBjoMW7GogW2SsU",
      ]
    `)
  })
  it('refuses a record moved to another name or changed', async () => {
    const { keys } = await newAccount(ME, 'something long', quick), a = await nameOf(keys, 'bills', 'a'), b = await nameOf(keys, 'bills', 'b'), blob = await seal(keys, a, 1)
    await expect(open(keys, b, blob)).rejects.toThrow(); await expect(open(keys, a, (blob[0] === 'A' ? 'B' : 'A') + blob.slice(1))).rejects.toThrow()
  })
  it('shows the server nothing readable', async () => {
    const { a, s, keys } = await pair(); await a.write(['transactions', tx('secret-id', 4200, 'Apollo Pharmacy')]); await sync(a, s.api, keys)
    const seen = JSON.stringify([...s.rows.values()]); for (const w of ['Apollo', 'secret-id', 'transactions', '4200', btoa('Apollo')]) expect(seen).not.toContain(w)
  })
})

describe('two devices', () => {
  it('end up with the same entries', async () => {
    const { a, b, both } = await pair(); await a.write(['transactions', tx('1', 10)]); await b.write(['transactions', tx('2', 20)]); await both()
    expect(amounts(a)).toEqual({ 1: 10, 2: 20 }); expect(amounts(b)).toEqual(amounts(a)); expect(a.waiting + b.waiting).toBe(0)
  })
  it('keep the later of two edits, whichever syncs first', async () => {
    for (const first of ['a', 'b'] as const) {
      const { a, b, s, keys, at, both } = await pair(); await a.write(['transactions', tx('1', 10)]); await both()
      at(5000); await a.write(['transactions', tx('1', 11)]); at(6000); await b.write(['transactions', tx('1', 12)])
      await sync(first === 'a' ? a : b, s.api, keys); await both(); await both(); expect([amounts(a), amounts(b)]).toEqual([{ 1: 12 }, { 1: 12 }])
    }
  })
  it('settle a dead heat the same way', async () => {
    const { a, b, both } = await pair(); await a.write(['transactions', tx('1', 30)]); await b.write(['transactions', tx('1', 40)]); await both(); await both(); expect(amounts(a)).toEqual(amounts(b))
  })
  it('delete on both, and an undo comes back on both', async () => {
    const { a, b, at, both } = await pair(); await a.write(['transactions', tx('1', 10)]); await both()
    at(2000); const undo = await a.write(['transactions', '1', null]); await both(); expect(amounts(b)).toEqual({})
    at(3000); await undo(); await both(); expect(amounts(b)).toEqual({ 1: 10 })
  })
  it('keep a change made while the last one was being sent', async () => {
    const { a, b, s, keys } = await pair(); await a.write(['transactions', tx('1', 10)])
    let once = true; s.calls.hold = async () => { if (once) { once = false; await a.write(['transactions', tx('1', 99)]) } }
    await sync(a, s.api, keys); await sync(b, s.api, keys); expect(amounts(a)).toEqual({ 1: 99 }); expect(amounts(b)).toEqual({ 1: 99 })
  })
  it('bring over a long history in pages', async () => {
    const { a, b, s, keys } = await pair(); s.page(70); await a.write(...Array.from({ length: 450 }, (_, i) => ['transactions', tx(`t${i}`, i + 1)] as ['transactions', Tx])); await sync(a, s.api, keys); await sync(b, s.api, keys)
    expect(b.book.transactions.length).toBe(450); expect(amounts(b)).toEqual(amounts(a))
  })
  it('pick up where a dropped connection left off', async () => {
    const { a, b, s, keys } = await pair(); await a.write(...Array.from({ length: 300 }, (_, i) => ['transactions', tx(`t${i}`, 1)] as ['transactions', Tx]))
    let n = 0; const flaky: Api = { pull: s.api.pull, push: async c => { const r = await s.api.push(c); if (n++ === 0) throw new Error('offline'); return r } }
    await expect(sync(a, flaky, keys)).rejects.toThrow('offline'); expect(a.waiting).toBe(300)
    await sync(a, s.api, keys); await sync(b, s.api, keys); expect(a.waiting).toBe(0); expect(b.book.transactions.length).toBe(300); expect(s.rows.size).toBe(300)
  })
  it('notice when sync was started again, and can rejoin without losing anything', async () => {
    const { a, b, s, keys, both } = await pair(); await a.write(['transactions', tx('1', 10)]); await both(); s.wipe()
    await expect(sync(b, s.api, keys)).rejects.toBeInstanceOf(StartedAgain)
    const next = await newAccount(ME, 'a new password', quick); await a.rejoin('two'); await sync(a, s.api, next.keys); await b.rejoin('two'); await sync(b, s.api, next.keys); expect(amounts(b)).toEqual({ 1: 10 })
  })
  it('leave records from a newer version alone', async () => {
    const { a, s, keys } = await pair(), name = await nameOf(keys, 'planets', '1'); s.rows.set(name, { name, rev: 1, blob: await seal(keys, name, { t: 'planets', id: '1', d: {}, at: 1 }) }); await sync(a, s.api, keys); expect(a.book.transactions).toEqual([])
  })
})
