import { describe, expect, it } from 'vitest'
import { calculate, parseRupees, rupees } from '../src/core/money'
import { atClock, clock, cycleFor, day, timeKnown, toClock, dayMonth, LAST_WORKING, paydayIn, nextUnpaid, nextUnpaidEvery, parts, previousCycle } from '../src/core/dates'
import { Ledger } from '../src/core/ledger'
import { cast } from '../src/core/cast'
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
  it('know the last working day of each month', () => {
    const last = (y: number, m: number) => dayMonth(paydayIn(y, m, LAST_WORKING))
    expect([last(2027, 1), last(2027, 2), last(2028, 2), last(2026, 9), last(2026, 10), last(2026, 12), last(2027, 13)]).toEqual(['29 Jan', '26 Feb', '29 Feb', '30 Sep', '30 Oct', '31 Dec', '31 Jan'])
    const c = cycleFor(LAST_WORKING, day(2026, 12, 31)); expect([c.start, c.nextPayday]).toEqual([day(2026, 12, 31), day(2027, 1, 29)])
    expect(previousCycle(LAST_WORKING, c)).toMatchObject({ start: day(2026, 11, 30), end: day(2026, 12, 30) }); expect(cycleFor(LAST_WORKING, day(2027, 1, 31)).start).toBe(day(2027, 1, 29))
  })
  it('find the next bill', () => { const now = day(2026, 12, 30); expect(dayMonth(nextUnpaid(3, undefined, now))).toBe('3 Jan'); expect(dayMonth(nextUnpaid(31, undefined, now))).toBe('31 Dec'); expect(dayMonth(nextUnpaid(31, day(2027, 1, 31), now))).toBe('28 Feb'); expect(dayMonth(nextUnpaid(3, day(2026, 11, 3), now))).toBe('3 Dec') })
})
describe('the time something happened', () => {
  const now = new Date(2027, 0, 2, 15, 20, 30).getTime(), today = day(2027, 1, 2)
  it('takes the time picked, and now when none is', () => {
    expect(atClock(today - 1, '21:05', undefined, now)).toBe(new Date(2027, 0, 1, 21, 5).getTime()); expect(atClock(today, '', undefined, now)).toBe(now)
    expect(atClock(today, '21:05', undefined, now)).toBe(now)
  })
  it('keeps the exact moment when the minute is left alone', () => {
    const was = new Date(2027, 0, 1, 9, 14, 37).getTime(); expect(toClock(was)).toBe('09:14')
    expect(atClock(today - 1, '09:14', was, now)).toBe(was); expect(atClock(today - 4, '09:14', was, now)).toBe(new Date(2026, 11, 29, 9, 14, 37).getTime()); expect(atClock(today - 1, '09:15', was, now)).toBe(new Date(2027, 0, 1, 9, 15).getTime())
  })
  it('says it on a 12-hour clock, and not at all when a file only gave the day', () => {
    expect(clock(new Date(2027, 0, 1, 14, 5).getTime())).toMatch(/^0?2:05.pm$/); const noon = new Date(2027, 0, 1, 12, 0).getTime()
    expect(timeKnown({ source: 'IMPORT', occurredAt: noon })).toBe(false); expect(timeKnown({ source: 'MANUAL', occurredAt: noon })).toBe(true)
  })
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
  it('keeps nothing back for a goal whose set-aside is off', () => {
    const off = new Ledger({ ...b, goals: b.goals.map(g => ({ ...g, autoSave: false })) }, now, { ...DEFAULT_SETTINGS, paydayDay: 5 })
    expect(off.left.goals).toEqual([]); expect(off.left.left).toBe(l.left.left + 300_000)
  })
  it('puts money taken out of a goal back in your account', () => {
    const save = { id: 's', name: 'Goal savings', type: 'SAVINGS' as const, openingBalance: 0, includeInLeft: false, createdAt: 0 }, move = (id: string, type: 'GOAL_SAVE' | 'GOAL_WITHDRAW', amount: number, accountId: string, toAccountId: string) => ({ id, type, amount, accountId, toAccountId, goalId: 'g', merchant: 'Goa', note: '', occurredAt: ms(29), source: 'MANUAL', createdAt: 0 })
    const at = (...more: ReturnType<typeof move>[]) => new Ledger({ ...b, accounts: [...b.accounts, save], transactions: [...b.transactions, ...more] }, now, { ...DEFAULT_SETTINGS, paydayDay: 5 })
    const put = move('m1', 'GOAL_SAVE', 100_000, 'a', 's'), out = move('m2', 'GOAL_WITHDRAW', 40_000, 's', 'a')
    expect([at(put).balance('a'), at(put).balance('s')]).toEqual([at().balance('a') - 100_000, 100_000])
    expect([at(put, out).balance('a'), at(put, out).balance('s')]).toEqual([at().balance('a') - 60_000, 60_000]); expect(at(put, out).goalSaved('g')).toBe(60_000)
  })
  it('knows who owes whom', () => { expect(l.balanceWith('p')).toBe(120_000) })
  it('measures the budget', () => { expect(l.budget).toMatchObject({ budget: 1_500_000, spent: 210_000, days: 6 }) })
})

describe('bills that skip months', () => {
  const now = day(2026, 11, 15), first = day(2026, 8, 31)
  it('are due only in their own months', () => {
    expect(nextUnpaidEvery(12, day(2026, 3, 31), 31, undefined, now)).toBe(day(2027, 3, 31)); expect(nextUnpaidEvery(12, day(2026, 3, 31), 31, day(2026, 3, 31), now)).toBe(day(2027, 3, 31))
    expect(nextUnpaidEvery(3, first, 31, first, now)).toBe(day(2026, 11, 30)); expect(nextUnpaidEvery(3, first, 31, day(2026, 11, 30), now)).toBe(day(2027, 2, 28))
  })
})
describe('who turns up, and a balance nobody gave', () => {
  const now = day(2026, 11, 15), ms = (n: number) => { const p = parts(n); return new Date(p.y, p.m - 1, p.d, 12).getTime() }
  const book = (opening: number) => { const b = emptyBook(); b.accounts.push({ id: 'a', name: 'HDFC', type: 'BANK', openingBalance: opening, includeInLeft: true, createdAt: 0 }); b.categories.push({ id: 'f', name: 'Eating out', icon: 'food', color: 'peach', kind: 'EXPENSE', sortOrder: 0 }); return b }
  const spend = (b: ReturnType<typeof book>, id: string, merchant: string, amount: number, d = now) => b.transactions.push({ id, type: 'EXPENSE', amount, accountId: 'a', categoryId: 'f', merchant, note: '', occurredAt: ms(d), source: 'MANUAL', createdAt: 0 })
  const led = (b: ReturnType<typeof book>) => new Ledger(b, now, { ...DEFAULT_SETTINGS, paydayDay: 1 })
  it('asks for a balance until there is one', () => { const b = book(0); expect(led(b).needsBalance).toBe(true); spend(b, '1', 'Chai', 2000); expect(led(b).needsBalance).toBe(true); const c = book(5_000_00); spend(c, '1', 'Chai', 9_000_00); expect(led(c).needsBalance).toBe(false) })
  it('says hello on a new book, with someone different on each page', () => { const c = cast(led(book(0)), 10); expect(c.today).toMatchObject({ who: 'penny', why: 'Saying hello' }); expect(new Set(Object.values(c).map(x => x.who)).size).toBe(4) })
  it('follows the latest spend, then a bill that is due, then being over', () => {
    const b = book(50_000_00); spend(b, '1', 'Chai', 2000); expect(cast(led(b), 10).today.who).toBe('cutting')
    b.bills.push({ id: 'e', name: 'Electricity', amount: 1_200_00, dueDay: 16, icon: 'bolt' }); expect(cast(led(b), 10).today).toMatchObject({ who: 'bijli', why: 'Electricity is due tomorrow' })
    spend(b, '2', 'Laptop', 90_000_00, now - 1); expect(cast(led(b), 10).today.who).toBe('mirchi')
  })
  it('gives a true reason when the first choice is already on Today', () => { const b = book(50_000_00); b.categories.push({ id: 't', name: 'Transport', icon: 'transport', color: 'sky', kind: 'EXPENSE', sortOrder: 1 }); spend(b, '1', 'Dinner', 100_00, now - 1); spend(b, '2', 'Uber', 300_00); b.transactions[1].categoryId = 't'; const c = cast(led(b), 10); expect(c.today.who).toBe('auto'); expect(c.money).toMatchObject({ who: 'pav', why: 'You spent on Eating out this month' }) })
  it('adds up a friend’s page', () => {
    const b = book(1); b.people.push({ id: 'p', name: 'Riya', color: 'sky' }); b.expenses.push({ id: 'x', title: 'Dinner', total: 1000_00, paidBy: ME, occurredAt: ms(now - 9), note: '' }, { id: 'y', title: 'Cab', total: 300_00, paidBy: 'p', occurredAt: ms(now), note: '' })
    b.shares.push({ id: '1', expenseId: 'x', personId: 'p', amount: 500_00 }, { id: '2', expenseId: 'y', personId: ME, amount: 150_00 }); b.settlements.push({ id: 's', personId: 'p', amount: 200_00, direction: 'THEY_PAID', method: 'UPI', occurredAt: ms(now), note: '' })
    const l = led(b), f = l.friend('p'); expect(f).toMatchObject({ bills: 2, youCovered: 500_00, theyCovered: 150_00, settled: 200_00, since: now - 9 }); expect(f.youCovered - f.theyCovered - f.settled).toBe(l.balanceWith('p'))
  })
})
