import type { Category, Kind } from './types'
const slug = (s: string) => s.toLowerCase().normalize('NFKD').replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '')
/** Starter categories get the same id on every device, so two phones joining one account share one "Groceries". */
export const starterId = (kind: Kind, name: string) => `start-${kind.toLowerCase()}-${slug(name)}`
const c = (name: string, icon: string, color: string, kind: Kind, sortOrder: number): Category => ({ id: starterId(kind, name), name, icon, color, kind, sortOrder })
export const STARTERS: Category[] = [
  c('Eating out', 'food', 'peach', 'EXPENSE', 0), c('Coffee', 'coffee', 'sand', 'EXPENSE', 1), c('Groceries', 'groceries', 'mint', 'EXPENSE', 2),
  c('Transport', 'transport', 'sky', 'EXPENSE', 3), c('Shopping', 'shopping', 'lavender', 'EXPENSE', 4), c('Snacks', 'snacks', 'pistachio', 'EXPENSE', 5),
  c('Fun & subscriptions', 'fun', 'rose', 'EXPENSE', 6), c('Personal care', 'personal', 'butter', 'EXPENSE', 7), c('Other', 'other', 'grey', 'EXPENSE', 8),
  c('Salary', 'income', 'lime', 'INCOME', 20), c('Freelance', 'income', 'lime', 'INCOME', 21), c('Pocket money', 'income', 'lime', 'INCOME', 22),
  c('Gift', 'income', 'lime', 'INCOME', 23), c('Other income', 'income', 'lime', 'INCOME', 24),
]
