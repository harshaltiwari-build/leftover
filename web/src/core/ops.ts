import { ME, type Account, type Bill, type Emi, type Expense, type Goal, type Group, type Id, type Settings, type Settlement, type Tx } from './types'
import { newId, type Store } from './store'
import { STARTERS } from './defaults'
import type { Ledger } from './ledger'

/** What each button does, the same way the Android app does it (data/LeftoverRepository.kt). Each returns its undo. */
type Writes = Parameters<Store['write']>
const base = () => ({ note: '', source: 'MANUAL', createdAt: Date.now(), occurredAt: Date.now() })
export const entry = (t: Partial<Tx> & Pick<Tx, 'type' | 'amount' | 'accountId'>): Tx => ({ id: newId(), merchant: '', ...base(), ...t })

export const setUp = (s: Store, a: { name: string; payday: number; income: number; balance: number; budget: number }) => s.write(
  ['settings', { ...s.settings, name: a.name.trim(), paydayDay: a.payday, usualIncome: a.income, monthlyBudget: a.budget } satisfies Settings],
  ...STARTERS.map(c => ['categories', c] as Writes[number]),
  ['accounts', { id: newId(), name: 'Main account', type: 'BANK', openingBalance: a.balance, includeInLeft: true, createdAt: Date.now() } satisfies Account])

export const deleteEntry = (s: Store, t: Tx) => {
  const b = s.book, gone = t.partOf ? b.transactions.filter(x => x.partOf === t.partOf || x.id === t.partOf) : [t], ids = new Set(gone.map(x => x.id)), w: Writes = []
  for (const x of gone) w.push(['transactions', x.id, null])
  for (const e of b.expenses) if (e.transactionId && ids.has(e.transactionId)) { w.push(['expenses', e.id, null]); for (const h of b.shares) if (h.expenseId === e.id) w.push(['shares', h.id, null]) }
  for (const x of b.settlements) if (x.transactionId && ids.has(x.transactionId)) w.push(['settlements', x.id, null])
  for (const x of b.txTags) if (ids.has(String(x.transactionId))) w.push(['txTags', x.id, null])
  for (const x of b.changes) if (ids.has(String(x.transactionId))) w.push(['changes', x.id, null])
  return s.write(...w)
}
export const payBill = (s: Store, l: Ledger, b: Bill, accountId: Id) => s.write(['bills', { ...b, paidThroughEpochDay: l.billDue(b) }], ['transactions', entry({ type: 'EXPENSE', amount: b.amount, accountId, categoryId: b.categoryId, merchant: b.name })])
export const payEmi = (s: Store, l: Ledger, e: Emi, accountId: Id) => {
  const paid = e.paidMonths + 1
  return s.write(['emis', { ...e, paidMonths: paid, paidThroughEpochDay: l.emiDue(e) ?? undefined, archived: paid >= e.totalMonths }], ['transactions', entry({ type: 'EXPENSE', amount: e.monthlyAmount, accountId, merchant: e.name, note: `EMI ${paid} of ${e.totalMonths}` })])
}
export const moveGoalMoney = (s: Store, g: Goal, amount: number, accountId: Id, put: boolean) => {
  const w: Writes = []; let savings = s.book.accounts.find(a => a.type === 'SAVINGS' && !a.archived)
  if (!savings) { savings = { id: 'start-goal-savings', name: 'Goal savings', type: 'SAVINGS', openingBalance: 0, includeInLeft: false, createdAt: Date.now() }; w.push(['accounts', savings]) }
  w.push(['transactions', entry({ type: put ? 'GOAL_SAVE' : 'GOAL_WITHDRAW', amount, accountId: put ? accountId : savings.id, toAccountId: put ? savings.id : accountId, goalId: g.id, merchant: g.name })])
  return s.write(...w)
}
/** Shares a total evenly to the paisa; the first few take the odd ones, so it always adds back up. */
export const evenly = (total: number, people: Id[]) => new Map(people.map((p, i) => [p, Math.floor(total / people.length) + (i < total % people.length ? 1 : 0)]))
export interface Split { title: string; total: number; paidBy: Id; accountId: Id; groupId?: Id; categoryId?: Id; occurredAt: number; shares: Map<Id, number> }
/** When you paid, your account goes down by the whole bill but only your part counts as spent. */
export const addSplit = (s: Store, x: Split) => {
  const w: Writes = [], t = x.paidBy === ME ? entry({ type: 'EXPENSE', amount: x.total, accountId: x.accountId, categoryId: x.categoryId, merchant: x.title, occurredAt: x.occurredAt, splitOthers: x.total - (x.shares.get(ME) ?? 0) }) : undefined
  const e: Expense = { id: newId(), title: x.title, total: x.total, paidBy: x.paidBy, groupId: x.groupId, categoryId: x.categoryId, occurredAt: x.occurredAt, transactionId: t?.id, note: '' }
  if (t) w.push(['transactions', t]); w.push(['expenses', e]); x.shares.forEach((amount, personId) => { if (amount > 0) w.push(['shares', { id: `${e.id}:${personId}`, expenseId: e.id, personId, amount }]) })
  return s.write(...w)
}
export const deleteSplit = (s: Store, e: Expense) => s.write(['expenses', e.id, null], ...s.book.shares.filter(h => h.expenseId === e.id).map(h => ['shares', h.id, null] as Writes[number]), ...(e.transactionId ? [['transactions', e.transactionId, null] as Writes[number]] : []))
export const settle = (s: Store, person: { id: Id; name: string }, amount: number, theyPaid: boolean, method: Settlement['method'], accountId: Id, groupId?: Id) => {
  const t = entry({ type: theyPaid ? 'REPAYMENT' : 'SETTLE_OUT', amount, accountId, merchant: person.name })
  return s.write(['transactions', t], ['settlements', { id: newId(), personId: person.id, amount, direction: theyPaid ? 'THEY_PAID' : 'YOU_PAID', method, occurredAt: t.occurredAt, groupId, transactionId: t.id, note: '' }])
}
export const saveGroup = (s: Store, g: Group, people: Id[]) => {
  const want = new Set(people), w: Writes = [['groups', g]]
  for (const m of s.book.members) if (m.groupId === g.id && !want.delete(m.personId)) w.push(['members', m.id, null])
  for (const p of want) w.push(['members', { id: `${g.id}:${p}`, groupId: g.id, personId: p }]); return s.write(...w)
}
/** Balances never change: the group's bills stay with each friend, just without the group. */
export const deleteGroup = (s: Store, id: Id) => {
  const w: Writes = [['groups', id, null]], b = s.book
  for (const m of b.members) if (m.groupId === id) w.push(['members', m.id, null])
  for (const e of b.expenses) if (e.groupId === id) w.push(['expenses', { ...e, groupId: undefined }])
  for (const x of b.settlements) if (x.groupId === id) w.push(['settlements', { ...x, groupId: undefined }])
  for (const x of b.recurring) if (x.groupId === id) w.push(['recurring', { ...x, groupId: undefined }]); return s.write(...w)
}
/** Sets the balance an account shows today, by moving where it started from. */
export const withBalance = (l: Ledger, a: Account, balance: number): Account => ({ ...a, openingBalance: a.openingBalance + balance - l.balance(a.id) })
