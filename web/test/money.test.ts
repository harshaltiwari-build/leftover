import { describe, expect, it } from 'vitest'
import { calculate, parseRupees, rupees } from '../src/core/money'
import { cycleFor, day, dayMonth, nextUnpaid, previousCycle } from '../src/core/dates'
import { Ledger } from '../src/core/ledger'
import { emptyBook, ME } from '../src/core/types'
import { DEFAULT_SETTINGS } from '../src/core/store'

describe('money', () => {
  it('reads the Indian way', () => { expect(rupees(123456700)).toBe('₹12,34,567'); expect(rupees(-100050)).toBe('−₹1,001'); expect(rupees(3333, { paise: true })).toBe('₹33.33'); expect(rupees(99900)).toBe('₹999') })
  it('takes amounts and nothing else', () => { expect(parseRupees('1,250.5')).toBe(125050); expect(parseRupees('₹ 20')).toBe(2000); for (const s of ['', '0', '-5', '1.234', 'ten', '1e9']) expect(parseRupees(s)).toBeNull() })
  it('does sums in the right order', () => { expect(calculate('120+45×2')).toBe(21000); expect(calculate('100−30÷4')).toBe(9250); expect(calculate('0.1+0.2')).toBe(30); for (const s of ['5÷0', '5+', '×5', '', '10−20']) expect(calculate(s)).toBeNull() })
})
describe('cycles', () => {
  it('run payday to payday, and shrink for short months', () => {
    const c = cycleFor(5, day(2026, 12, 30)); expect([dayMonth(c.start), dayMonth(c.end), c.nextPayday]).toEqual(['5 Dec', '4 Jan', day(2027, 1, 5)])
    const f = cycleFor(31, day(2027, 3, 1)); expect([dayMonth(f.start), dayMonth(f.nextPayday)]).toEqual(['28 Feb', '31 Mar']); expect(dayMonth(previousCycle(31, f).start)).toBe('31 Jan')
  })
  it('find the next bill', () => { const now = day(2026, 12, 30); expect(dayMonth(nextUnpaid(3, undefined, now))).toBe('3 Jan'); expect(dayMonth(nextUnpaid(31, undefined, now))).toBe('31 Dec'); expect(dayMonth(nextUnpaid(31, day(2027, 1, 31), now))).toBe('28 Feb'); expect(dayMonth(nextUnpaid(3, day(2026, 11, 3), now))).toBe('3 Dec') })
})
describe('the ledger', () => {
  const now = day(2026, 12, 30), ms = (d: number) => new Date(2026, 11, d, 12).getTime(), b = emptyBook()
  b.accounts.push({ id: 'a', name: 'Main', type: 'BANK', openingBalance: 0, includeInLeft: true, createdAt: 0 }, { id: 'c', name: 'Card', type: 'CARD', openingBalance: 0, includeInLeft: true, statementDay: 15, dueDay: 5, createdAt: 0 })
  const t = (id: string, type: 'EXPENSE' | 'INCOME' | 'REFUND' | 'TRANSFER', amount: number, d: number, more = {}) => b.transactions.push({ id, type, amount, accountId: 'a', merchant: '', note: '', occurredAt: ms(d), source: 'MANUAL', createdAt: 0, ...more })
  t('1', 'INCOME', 4_800_000, 5); t('2', 'EXPENSE', 240_000, 27, { splitOthers: 180_000, categoryId: 'food' }); t('3', 'REFUND', 10_000, 28, { categoryId: 'food' }); t('4', 'EXPENSE', 50_000, 10, { accountId: 'c' }); t('5', 'EXPENSE', 20_000, 20, { accountId: 'c' }); t('6', 'EXPENSE', 30_000, 30); t('7', 'EXPENSE', 99_000, 1)
  b.bills.push({ id: 'r', name: 'Rent', amount: 900_000, dueDay: 5, icon: 'home' }, { id: 'x', name: 'Old', amount: 1, dueDay: 5, icon: 'home', archived: true })
  b.goals.push({ id: 'g', name: 'Goa', target: 3_000_000, perCycle: 300_000, cover: 'goa', createdAt: 0 })
  b.people.push({ id: 'p', name: 'Riya', color: 'sky' }); b.expenses.push({ id: 'e1', title: 'Dinner', total: 240_000, paidBy: ME, occurredAt: ms(27), note: '' }, { id: 'e2', title: 'Wi-Fi', total: 120_000, paidBy: 'p', occurredAt: ms(24), note: '' })
  b.shares.push({ id: 's1', expenseId: 'e1', personId: 'p', amount: 180_000 }, { id: 's2', expenseId: 'e2', personId: ME, amount: 60_000 })
  const l = new Ledger(b, now, { ...DEFAULT_SETTINGS, paydayDay: 5, monthlyBudget: 1_500_000 })
  it('counts only your own spending', () => { expect(l.totalSpent()).toBe(60_000 - 10_000 + 50_000 + 20_000 + 30_000 + 60_000); expect(l.spent('food')).toBe(50_000); expect(l.perDay().reduce((a, n) => a + n, 0)).toBe(l.totalSpent()) })
  it('keeps back rent, the card bill and the goal', () => {
    expect(l.left.inAccounts).toBe(4_800_000 - 240_000 + 10_000 - 30_000 - 99_000); expect(l.left.bills.map(x => x.amount)).toEqual([900_000]); expect(l.left.cards.map(x => x.amount)).toEqual([50_000]); expect(l.left.goals.map(x => x.amount)).toEqual([300_000])
    expect(l.left.left).toBe(4_441_000 - 1_250_000); expect(l.left.days).toBe(6); expect(l.safeToday.target).toBe(Math.floor((3_191_000 + 30_000) / 6 / 100) * 100)
  })
  it('knows who owes whom', () => { expect(l.balanceWith('p')).toBe(120_000) })
  it('measures the budget', () => { expect(l.budget).toMatchObject({ budget: 1_500_000, spent: 210_000, days: 6 }) })
})
