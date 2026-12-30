import { expect, it } from 'vitest'
import { Ledger } from '../src/core/ledger'
import { newAccount, type Keys } from '../src/core/crypto'
import { addSplit, deleteEntry, entry, moveGoalMoney, payBill, saveGroup, settle, setUp } from '../src/core/ops'
import { memoryDisk, newId, Store } from '../src/core/store'
import { today, day, parts } from '../src/core/dates'
import { sync, type Api } from '../src/core/sync'
import { ME } from '../src/core/types'

/**
 * One account, the web app and the Android app, through the real server. Both must work out the same numbers from the
 * same entries, in both directions. Needs a computer that can build the Android app:
 * `SERVER=http://localhost:8799 PAIR=1 npm test -- pair`.
 */
declare const process: { env: Record<string, string | undefined> }
const at = process.env.SERVER ?? ''
const sums = (s: Store) => {
  const l = new Ledger(s.book, today(), s.settings), b = s.book, by = <T extends { name: string }>(a: T[], f: (x: T) => number) => a.map(x => `${x.name} ${f(x)}`).sort()
  return {
    spent: l.totalSpent(), income: l.income(), left: l.left.left, safe: l.safeToday.target, budget: s.settings.monthlyBudget, name: s.settings.name, payday: s.settings.paydayDay,
    accounts: by(l.accounts, a => l.balance(a.id)), friends: by(b.people, p => l.balanceWith(p.id)), goals: by(b.goals, g => l.goalSaved(g.id)), bills: by(b.bills, x => l.billDue(x)),
    categories: l.byCategory().filter(c => c.category).map(c => `${c.category!.name} ${c.amount}`).sort(), entries: b.transactions.map(t => `${t.type} ${t.merchant} ${t.amount} ${t.note}`).sort(),
    members: b.members.map(m => `${b.groups.find(g => g.id === m.groupId)?.name}: ${b.people.find(p => p.id === m.personId)?.name}`).sort(), tags: b.tags.length + b.txTags.length, changes: b.changes.length,
  }
}
it.skipIf(!at || !process.env.PAIR)('the web app and the Android app agree', async () => {
  // @ts-ignore only this test runs in Node with these
  const { execFile } = await import('node:child_process'), { promisify } = await import('node:util'), { readFileSync, writeFileSync, mkdtempSync } = await import('node:fs'), { tmpdir } = await import('node:os')
  const email = `test-${newId().slice(0, 8)}@example.test`, password = 'four plain test words', s = new Store(memoryDisk()); await s.open()
  const { account, keys: raw } = await newAccount(email, password), keys: Keys = raw; let auth: Record<string, string> = {}
  const call = async <T,>(path: string, method = 'GET', data?: unknown): Promise<T> => {
    const r = await fetch(at + path, { method, headers: { 'x-leftover': '1', 'content-type': 'application/json', ...auth }, body: data === undefined ? undefined : JSON.stringify(data) }), text = await r.text()
    if (!r.ok) throw new Error(`${r.status} ${text}`); return JSON.parse(text)
  }
  const api: Api = { pull: n => call(`/api/sync?since=${n}`), push: changes => call('/api/sync', 'POST', { changes }) }
  auth = { authorization: `Bearer ${(await call<{ token: string }>('/api/signup', 'POST', { email, ...account, app: true, label: 'Web' })).token}` }
  try {
    const now = Date.now(), p = parts(today()), food = 'start-expense-eating-out', ledger = () => new Ledger(s.book, today(), s.settings)
    await setUp(s, { name: 'आशा', payday: 1, income: 52_000_00, balance: 25_000_00, budget: 20_000_00 }); const bank = s.book.accounts[0].id
    await s.write(['accounts', { id: newId(), name: 'Visa', type: 'CARD', openingBalance: -1_200_00, includeInLeft: true, dueDay: 5, statementDay: 20, createdAt: now }])
    for (const [m, n, c] of [['Swiggy', 240_50, food], ['Auto', 120_00, 'start-expense-transport'], ['चाय', 20_00, 'start-expense-snacks']] as const) await s.write(['transactions', entry({ type: 'EXPENSE', amount: n, accountId: bank, merchant: m, categoryId: c })])
    await s.write(['transactions', entry({ type: 'INCOME', amount: 52_000_00, accountId: bank, merchant: 'Salary', categoryId: 'start-income-salary' })], ['transactions', entry({ type: 'REFUND', amount: 40_00, accountId: bank, merchant: 'Swiggy', categoryId: food })])
    const goal = { id: newId(), name: 'Goa', target: 30_000_00, perCycle: 5_000_00, cover: 'trip', createdAt: now }; await s.write(['goals', goal]); await moveGoalMoney(s, goal, 2_000_00, bank, true)
    await s.write(['bills', { id: newId(), name: 'Netflix', amount: 649_00, dueDay: p.d, icon: 'tv', categoryId: 'start-expense-fun-subscriptions', accountId: bank }], ['bills', { id: newId(), name: 'Rent', amount: 9_000_00, dueDay: 28, icon: 'home' }])
    await payBill(s, ledger(), s.book.bills.find(b => b.name === 'Netflix')!, bank)
    const rohan = { id: newId(), name: 'Rohan', color: 'sky' }, meera = { id: newId(), name: 'Meera', color: 'rose' }, flat = { id: newId(), name: 'Flat 402', kind: 'HOME' }
    await s.write(['people', rohan], ['people', meera]); await saveGroup(s, flat, [rohan.id, meera.id])
    await addSplit(s, { title: 'Dinner', total: 1000_00, paidBy: ME, accountId: bank, groupId: flat.id, categoryId: food, occurredAt: now, shares: new Map([[ME, 333_34], [rohan.id, 333_33], [meera.id, 333_33]]) })
    await addSplit(s, { title: 'Cab', total: 300_00, paidBy: rohan.id, accountId: bank, categoryId: 'start-expense-transport', occurredAt: now, shares: new Map([[ME, 150_00], [rohan.id, 150_00]]) })
    await settle(s, meera, 100_00, true, 'UPI', bank, flat.id); await sync(s, api, keys)
    const here = sums(s); expect(here.spent).toBeGreaterThan(0)

    const dir = mkdtempSync(`${tmpdir()}/pair-`); writeFileSync(`${dir}/web.json`, JSON.stringify(here))
    // Not the blocking kind: a connection left idle meanwhile would be found dead afterwards.
    await promisify(execFile)('./gradlew', ['--offline', '-q', ':app:testQaUnitTest', '--rerun', '--tests', '*shares an account with the web app*'], { cwd: '..', env: { ...process.env, LEFTOVER_PAIR: [at, email, password, dir].join('|') } })
    await sync(s, api, keys); expect(sums(s)).toEqual(JSON.parse(readFileSync(`${dir}/android.json`, 'utf8')))
    expect(s.book.transactions.some(t => t.merchant === 'From Android')).toBe(true); expect(s.book.transactions.some(t => t.merchant === 'Auto')).toBe(false); expect(day(p.y, p.m, p.d)).toBe(today())
    await deleteEntry(s, s.book.transactions.find(t => t.merchant === 'From Android')!); await sync(s, api, keys)
  } finally { await call('/api/account', 'DELETE') }
}, 300_000)
