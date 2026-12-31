/** The same records the Android app keeps, with ids that mean the same thing on every device. Amounts are whole paise. */
export type Id = string
export type AccountType = 'BANK' | 'CASH' | 'CARD' | 'SAVINGS' | 'INVESTMENT' | 'LOAN'
export type TxType = 'EXPENSE' | 'INCOME' | 'TRANSFER' | 'REFUND' | 'REPAYMENT' | 'SETTLE_OUT' | 'GOAL_SAVE' | 'GOAL_WITHDRAW'
export type Kind = 'EXPENSE' | 'INCOME'
export type Feeling = 'NEEDED' | 'WORTH_IT' | 'REGRET'

export interface Account { id: Id; name: string; type: AccountType; openingBalance: number; includeInLeft: boolean; dueDay?: number; statementDay?: number; archived?: boolean; createdAt: number }
export interface Category { id: Id; name: string; icon: string; color: string; kind: Kind; budgetLimit?: number; rollover?: boolean; hidden?: boolean; sortOrder: number }
export interface Tx {
  id: Id; type: TxType; amount: number; accountId: Id; toAccountId?: Id; categoryId?: Id; goalId?: Id; merchant: string; note: string
  occurredAt: number; splitOthers?: number; excludeFromBudgets?: boolean; source: string; createdAt: number; feeling?: Feeling; partOf?: Id; importId?: Id
}
export interface Goal { id: Id; name: string; target: number; perCycle: number; cover: string; targetEpochDay?: number; autoSave?: boolean; archived?: boolean; createdAt: number }
export interface Bill {
  id: Id; name: string; amount: number; dueDay: number; icon: string; categoryId?: Id; accountId?: Id; remindDaysBefore?: number
  isSubscription?: boolean; shared?: boolean; paidThroughEpochDay?: number; archived?: boolean
  /** Months from one payment to the next, and one day it falls on, for a bill that skips months. */
  everyMonths?: number; firstDueEpochDay?: number
}
export interface Emi {
  id: Id; name: string; monthlyAmount: number; totalMonths: number; paidMonths: number; dueDay: number; annualRateBps?: number; accountId?: Id
  paidThroughEpochDay?: number; archived?: boolean; createdAt: number
}
export interface Person { id: Id; name: string; upiId?: string; color: string; archived?: boolean }
export interface Group { id: Id; name: string; kind: string; budget?: number; startEpochDay?: number; endEpochDay?: number; archived?: boolean }
export interface Member { id: Id; groupId: Id; personId: Id }
/** paidBy is a person's id, or "me". */
export interface Expense { id: Id; title: string; total: number; paidBy: Id; groupId?: Id; categoryId?: Id; occurredAt: number; transactionId?: Id; note: string; importId?: Id }
export interface Share { id: Id; expenseId: Id; personId: Id; amount: number }
export interface Settlement {
  id: Id; personId: Id; amount: number; direction: 'YOU_PAID' | 'THEY_PAID'; method: 'UPI' | 'CASH'; occurredAt: number; groupId?: Id
  transactionId?: Id; note: string; covers?: Id[]; importId?: Id
}
export interface Settings {
  id: 'settings'; name: string; paydayDay: number; incomeType: string; usualIncome: number; monthlyBudget: number; hideBalances: boolean
  irregularIncome?: boolean; upiId?: string; yearTarget?: number; yearTargetYear?: number
}

export interface Tables {
  settings: Settings; accounts: Account; categories: Category; transactions: Tx; goals: Goal; bills: Bill; emis: Emi; people: Person; groups: Group
  members: Member; expenses: Expense; shares: Share; settlements: Settlement
  // Kept and synced so nothing is lost between devices, though the web app has no page for them yet.
  wishes: Extra; rules: Extra; tags: Extra; txTags: Extra; templates: Extra; perks: Extra; challenges: Extra; recurring: Extra; changes: Extra; imports: Extra
}
export type Extra = { id: Id } & Record<string, unknown>
export type Table = keyof Tables
export const TABLES: Table[] = ['settings', 'accounts', 'categories', 'transactions', 'goals', 'bills', 'emis', 'people', 'groups', 'members', 'expenses',
  'shares', 'settlements', 'wishes', 'rules', 'tags', 'txTags', 'templates', 'perks', 'challenges', 'recurring', 'changes', 'imports']
export type Book = { [T in Table]: Tables[T][] }
export const ME = 'me'
export const emptyBook = (): Book => Object.fromEntries(TABLES.map(t => [t, []])) as unknown as Book
