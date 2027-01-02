import { ME, type Account, type Bill, type Book, type Category, type Emi, type Goal, type Id, type Settings, type Tx } from './types'
import { cycleDays, cycleFor, dayMonth, dayOf, dayOfCycle, daysToPayday, inCycle, nextUnpaid, nextUnpaidEvery, occurrence, parts, previousCycle, type Cycle, type Day } from './dates'
import { floorRupee } from './money'

/** One line of "How?": what is kept back, and why. */
export interface Line { label: string; amount: number; detail: string }
export interface Left { inAccounts: number; bills: Line[]; cards: Line[]; goals: Line[]; left: number; days: number }
const sum = <T>(a: T[], f: (x: T) => number) => a.reduce((n, x) => n + f(x), 0)

/** What one entry does to one account. A card's balance goes below zero as money is owed. */
export const effect = (t: Tx, account: Id) => {
  let n = 0
  // Into or out of a goal is saved like any move: from [accountId], to [toAccountId].
  const move = t.type === 'TRANSFER' || t.type === 'GOAL_SAVE' || t.type === 'GOAL_WITHDRAW'
  if (t.accountId === account) n += move || t.type === 'EXPENSE' || t.type === 'SETTLE_OUT' ? -t.amount : t.amount
  if (t.toAccountId === account && move) n += t.amount
  return n
}
/** Your own spending from an entry: friends' parts and refunds are taken off. */
export const own = (t: Tx) => t.type === 'EXPENSE' ? t.amount - (t.splitOthers ?? 0) : t.type === 'REFUND' ? -t.amount : 0

/** Every number the app shows, worked out from the records. The rules are the Android app's (domain/Ledger.kt). */
export class Ledger {
  readonly settings: Settings
  readonly cycle: Cycle
  readonly accounts: Account[]
  readonly categories: Category[]
  private byAccount = new Map<Id, number>()
  private dates = new Map<Id, Day>()
  constructor(readonly book: Book, readonly today: Day, settings: Settings) {
    this.settings = settings
    this.cycle = cycleFor(settings.paydayDay, today)
    this.accounts = book.accounts.filter(a => !a.archived)
    this.categories = [...book.categories].sort((a, b) => a.sortOrder - b.sortOrder || (a.id < b.id ? -1 : 1))
    for (const a of book.accounts) this.byAccount.set(a.id, a.openingBalance)
    for (const t of book.transactions) {
      this.dates.set(t.id, dayOf(t.occurredAt))
      for (const id of new Set([t.accountId, t.toAccountId])) if (id && this.byAccount.has(id)) this.byAccount.set(id, this.byAccount.get(id)! + effect(t, id))
    }
  }
  date(t: Tx) { return this.dates.get(t.id) ?? dayOf(t.occurredAt) }
  balance(id: Id) { return this.byAccount.get(id) ?? 0 }
  account(id?: Id) { return this.book.accounts.find(a => a.id === id) }
  category(id?: Id) { return this.book.categories.find(c => c.id === id) }
  previous(c = this.cycle) { return previousCycle(this.settings.paydayDay, c) }

  shareOf(expense: Id, person: Id) { return sum(this.book.shares.filter(s => s.expenseId === expense && s.personId === person), s => s.amount) }
  /** Your part of bills a friend paid. It's spending even though your account never moved. */
  private friendsPaid(test: (d: Day, category?: Id) => boolean) {
    return sum(this.book.expenses.filter(e => e.paidBy !== ME && test(dayOf(e.occurredAt), e.categoryId)), e => this.shareOf(e.id, ME))
  }
  spentBetween(from: Day, to: Day, category?: Id) {
    return sum(this.book.transactions.filter(t => { const d = this.date(t); return !t.excludeFromBudgets && d >= from && d <= to && (!category || t.categoryId === category) }), own)
      + this.friendsPaid((d, c) => d >= from && d <= to && (!category || c === category))
  }
  spent(category: Id, c = this.cycle) { return this.spentBetween(c.start, c.end, category) }
  totalSpent(c = this.cycle, upTo?: number) { return this.spentBetween(c.start, upTo == null ? c.end : Math.min(c.end, c.start + upTo - 1)) }
  income(c = this.cycle) { return sum(this.book.transactions.filter(t => t.type === 'INCOME' && inCycle(c, this.date(t))), t => t.amount) }
  /** One amount for each day of a cycle, for the bars. */
  perDay(c = this.cycle) { return Array.from({ length: cycleDays(c) }, (_, i) => this.spentBetween(c.start + i, c.start + i)) }
  byCategory(c = this.cycle) {
    const m = new Map<Id | undefined, number>()
    for (const t of this.book.transactions) if (!t.excludeFromBudgets && inCycle(c, this.date(t)) && own(t)) m.set(t.categoryId, (m.get(t.categoryId) ?? 0) + own(t))
    for (const e of this.book.expenses) if (e.paidBy !== ME && inCycle(c, dayOf(e.occurredAt))) m.set(e.categoryId, (m.get(e.categoryId) ?? 0) + this.shareOf(e.id, ME))
    return [...m].filter(([, n]) => n > 0).map(([id, amount]) => ({ category: this.category(id), amount })).sort((a, b) => b.amount - a.amount)
  }

  goalSaved(id: Id) { return sum(this.book.transactions.filter(t => t.goalId === id), t => t.type === 'GOAL_SAVE' ? t.amount : t.type === 'GOAL_WITHDRAW' ? -t.amount : 0) }
  goalSavedThisCycle(id: Id) { return sum(this.book.transactions.filter(t => t.goalId === id && t.type === 'GOAL_SAVE' && inCycle(this.cycle, this.date(t))), t => t.amount) }
  billDue(b: Bill) { return (b.everyMonths ?? 1) > 1 && b.firstDueEpochDay != null ? nextUnpaidEvery(b.everyMonths!, b.firstDueEpochDay, b.dueDay, b.paidThroughEpochDay, this.today) : nextUnpaid(b.dueDay, b.paidThroughEpochDay, this.today) }
  emiDue(e: Emi) { return e.archived || e.totalMonths <= e.paidMonths ? null : nextUnpaid(e.dueDay, e.paidThroughEpochDay, this.today) }
  owed(card: Account) { return Math.max(0, -this.balance(card.id)) }
  /** What's on a card's last statement and when it's due, when both its days are known. */
  cardBill(card: Account): { billed: number; due: Day } | null {
    if (!card.statementDay || !card.dueDay) return null
    const p = parts(this.today), here = occurrence(p.y, p.m, card.statementDay), last = here > this.today ? occurrence(p.y, p.m - 1, card.statementDay) : here
    const l = parts(last), same = occurrence(l.y, l.m, card.dueDay), due = same > last ? same : occurrence(l.y, l.m + 1, card.dueDay)
    const since = sum(this.book.transactions.filter(t => t.accountId === card.id && this.date(t) > last), t => t.type === 'EXPENSE' ? t.amount : t.type === 'REFUND' ? -t.amount : 0)
    const owed = this.owed(card)
    return { billed: owed - Math.min(Math.max(since, 0), owed), due }
  }

  /** Nobody has said yet how much money there is: every counted account began at zero, and it's below zero or no money ever came in. */
  get needsBalance() {
    const counted = this.accounts.filter(a => a.includeInLeft && a.type !== 'CARD'), ids = new Set<Id | undefined>(counted.map(a => a.id))
    const moneyIn = (t: Tx) => t.type === 'TRANSFER' || t.type === 'GOAL_WITHDRAW' ? ids.has(t.toAccountId) : ['INCOME', 'REFUND', 'REPAYMENT'].includes(t.type) && ids.has(t.accountId)
    return counted.every(a => !a.openingBalance) && (sum(counted, a => this.balance(a.id)) < 0 || !this.book.transactions.some(moneyIn))
  }

  private _left?: Left
  /** Money you can use before payday: bank and cash, less bills, card dues and goal money still to come out. */
  get left(): Left {
    if (this._left) return this._left
    const by = this.cycle.nextPayday
    const inAccounts = sum(this.accounts.filter(a => a.includeInLeft && (a.type === 'BANK' || a.type === 'CASH')), a => this.balance(a.id))
    const bills: Line[] = []
    for (const b of this.book.bills) if (!b.archived) { const d = this.billDue(b); if (d <= by) bills.push({ label: b.name, amount: b.amount, detail: `Due ${dayMonth(d)}` }) }
    for (const e of this.book.emis) { const d = this.emiDue(e); if (d != null && d <= by) bills.push({ label: e.name, amount: e.monthlyAmount, detail: `EMI · due ${dayMonth(d)}` }) }
    const cards: Line[] = []
    for (const a of this.accounts) if (a.type === 'CARD' && a.includeInLeft) {
      const c = this.cardBill(a), owed = this.owed(a)
      if (c) { if (c.billed > 0 && c.due <= by) cards.push({ label: a.name, amount: c.billed, detail: `Billed · due ${dayMonth(c.due)}` }) }
      else { const due = a.dueDay ? nextUnpaid(a.dueDay, undefined, this.today) : null; if (owed > 0 && (due == null || due <= by)) cards.push({ label: a.name, amount: owed, detail: due == null ? 'Owed now' : `Due ${dayMonth(due)}` }) }
    }
    const goals: Line[] = []
    for (const g of this.book.goals) if (!g.archived) { const n = this.goalStillToSetAside(g); if (n > 0) goals.push({ label: g.name, amount: n, detail: 'This month' }) }
    const left = inAccounts - sum([...bills, ...cards, ...goals], l => l.amount)
    return this._left = { inAccounts, bills, cards, goals, left, days: daysToPayday(this.cycle, this.today) }
  }
  /** Nothing while its set-aside is switched off, here or in the Android app. */
  goalStillToSetAside(g: Goal) { return g.autoSave === false ? 0 : Math.min(Math.max(0, g.perCycle - this.goalSavedThisCycle(g.id)), Math.max(0, g.target - this.goalSaved(g.id))) }

  /** What was left this morning, shared evenly over the days to payday. */
  get safeToday() {
    const spent = Math.max(0, sum(this.book.transactions.filter(t => this.date(t) === this.today && !t.excludeFromBudgets), own)), { left, days } = this.left
    const target = floorRupee(Math.max(0, left + spent) / days)
    return { target, spent, left: target - spent }
  }
  get budget() {
    const limits = sum(this.categories.filter(c => c.kind === 'EXPENSE' && !c.hidden), c => c.budgetLimit ?? 0), budget = this.settings.monthlyBudget > 0 ? this.settings.monthlyBudget : limits
    if (budget <= 0) return null
    const spent = Math.max(0, this.totalSpent()), days = daysToPayday(this.cycle, this.today)
    return { budget, spent, left: budget - spent, days, pace: Math.min(1, dayOfCycle(this.cycle, this.today) / cycleDays(this.cycle)), perDay: floorRupee(Math.max(0, budget - spent) / days) }
  }

  /** Above zero, they owe you. Below, you owe them. */
  balanceWith(person: Id) {
    let n = 0
    for (const e of this.book.expenses) if (e.paidBy === ME) n += this.shareOf(e.id, person); else if (e.paidBy === person) n -= this.shareOf(e.id, ME)
    for (const s of this.book.settlements) if (s.personId === person) n += s.direction === 'THEY_PAID' ? -s.amount : s.amount
    return n
  }
  /** The numbers on a friend's page: what you covered, less what they covered, less what's been paid back, is the balance. */
  friend(id: Id) {
    const bills = this.book.expenses.filter(e => (e.paidBy === ME && this.shareOf(e.id, id) > 0) || (e.paidBy === id && this.shareOf(e.id, ME) > 0)), paid = this.book.settlements.filter(s => s.personId === id), days = [...bills, ...paid].map(x => dayOf(x.occurredAt)), inside = new Set(this.book.members.filter(m => m.personId === id).map(m => m.groupId))
    return { bills: bills.length, youCovered: sum(bills.filter(e => e.paidBy === ME), e => this.shareOf(e.id, id)), theyCovered: sum(bills.filter(e => e.paidBy === id), e => this.shareOf(e.id, ME)), settled: sum(paid, s => s.direction === 'THEY_PAID' ? s.amount : -s.amount), since: days.length ? Math.min(...days) : undefined, groups: this.book.groups.filter(g => inside.has(g.id) && !g.archived) }
  }
  /** Each member's standing in a group, and the fewest payments that square it. */
  groupPlan(group: Id) {
    const nets = new Map<Id, number>([[ME, 0]]), add = (id: Id, n: number) => nets.set(id, (nets.get(id) ?? 0) + n)
    for (const m of this.book.members) if (m.groupId === group) add(m.personId, 0)
    for (const e of this.book.expenses) if (e.groupId === group) { add(e.paidBy, e.total); for (const s of this.book.shares) if (s.expenseId === e.id) add(s.personId, -s.amount) }
    for (const s of this.book.settlements) if (s.groupId === group) { const n = s.direction === 'YOU_PAID' ? s.amount : -s.amount; add(ME, n); add(s.personId, -n) }
    const up = [...nets].filter(([, n]) => n > 0), down = [...nets].filter(([, n]) => n < 0).map(([i, n]) => [i, -n] as [Id, number]), plan: { from: Id; to: Id; amount: number }[] = []
    while (up.length && down.length) {
      up.sort((a, b) => b[1] - a[1]); down.sort((a, b) => b[1] - a[1])
      const n = Math.min(up[0][1], down[0][1]); plan.push({ from: down[0][0], to: up[0][0], amount: n })
      if (!(up[0][1] -= n)) up.shift(); if (!(down[0][1] -= n)) down.shift()
    }
    return { nets, plan }
  }
}
