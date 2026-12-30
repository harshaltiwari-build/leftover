import { ME, TABLES, type Book, type Id, type Table } from './types'
import { newId, type Store } from './store'
import { STARTERS, starterId } from './defaults'

/** Which fields point at another record. "people" also covers "you", written 0 in a backup and "me" here. A * marks a list. */
export const REFS: Partial<Record<Table, Record<string, string>>> = {
  transactions: { accountId: 'accounts', toAccountId: 'accounts', categoryId: 'categories', goalId: 'goals', partOf: 'transactions', importId: 'imports' },
  bills: { categoryId: 'categories', accountId: 'accounts' }, emis: { accountId: 'accounts' }, members: { groupId: 'groups', personId: 'people' },
  expenses: { paidBy: 'people', groupId: 'groups', categoryId: 'categories', transactionId: 'transactions', importId: 'imports' }, shares: { expenseId: 'expenses', personId: 'people' },
  settlements: { personId: 'people', groupId: 'groups', transactionId: 'transactions', covers: 'expenses*', importId: 'imports' },
  wishes: { categoryId: 'categories' }, rules: { categoryId: 'categories' }, txTags: { transactionId: 'transactions', tagId: 'tags' }, templates: { categoryId: 'categories', accountId: 'accounts' },
  perks: { accountId: 'accounts' }, challenges: { categoryId: 'categories' }, recurring: { paidBy: 'people', participants: 'people*', groupId: 'groups', categoryId: 'categories', accountId: 'accounts' },
  changes: { transactionId: 'transactions' }, imports: { groupId: 'groups', people: 'people*', categories: 'categories*' },
}
/** Joined by two ids, so the same pair is the same record on every device. */
const PAIRS: Partial<Record<Table, [string, string]>> = { members: ['groupId', 'personId'], txTags: ['transactionId', 'tagId'], shares: ['expenseId', 'personId'] }
type Raw = Record<string, unknown>

/** Reads a backup made by the Android app (or this one). Throws a sentence to show when it can't. */
export const readBackup = (text: string): Book => {
  let o: Raw; try { o = JSON.parse(text) } catch { throw new Error('That file isn’t a Leftover backup.') }
  if (o?.format === 'leftover-backup-encrypted') throw new Error('This backup has a passphrase. Make one without it in the app, under Storage and backup.')
  if (o?.format !== 'leftover-backup') throw new Error('That file isn’t a Leftover backup.')
  if (Number(o.version) > 1) throw new Error('This backup is from a newer Leftover.')
  const ids = new Map<string, Id>([['people/0', ME]]), rows = (t: Table) => (Array.isArray(o[t]) ? o[t] as Raw[] : [])
  for (const t of TABLES) for (const r of rows(t)) if (r.id != null) {
    const start = t === 'categories' && STARTERS.find(c => c.kind === r.kind && c.name === r.name)
    ids.set(`${t}/${r.id}`, start && ![...ids.values()].includes(start.id) ? starterId(start.kind, start.name) : newId())
  }
  const book = Object.fromEntries(TABLES.map(t => [t, rows(t).map(r => {
    const d: Raw = { ...r, id: ids.get(`${t}/${r.id}`) }
    for (const [f, to] of Object.entries(REFS[t] ?? {})) {
      const one = (v: unknown) => ids.get(`${to.replace('*', '')}/${v}`)
      d[f] = to.endsWith('*') ? String(r[f] ?? '').split(',').map(s => s.trim()).filter(Boolean).map(one).filter(Boolean) : r[f] == null ? undefined : one(r[f])
    }
    const p = PAIRS[t]; if (p) d.id = `${d[p[0]]}:${d[p[1]]}`; if (t === 'perks') d.id = String(d.accountId)
    return d
  })])) as unknown as Book
  const s = (o.settings ?? {}) as Raw
  book.settings = [{ id: 'settings', name: String(s.name ?? ''), paydayDay: Number(s.paydayDay) || 1, incomeType: String(s.incomeType ?? 'Salary'), usualIncome: Number(s.usualIncome) || 0, monthlyBudget: Number(s.monthlyBudget) || 0, hideBalances: !!s.hideBalances, irregularIncome: !!s.irregularIncome, upiId: s.upiId ? String(s.upiId) : undefined, yearTarget: Number(s.yearTarget) || 0, yearTargetYear: Number(s.yearTargetYear) || 0 }]
  if (!book.accounts.length) throw new Error('This backup has no accounts, so there is nothing to bring in.')
  return book
}
/** The same file the Android app makes, so either can open the other's. */
export const writeBackup = (book: Book, now = Date.now()): string => {
  const ids = new Map<string, number>([[`people/${ME}`, 0]]), rows = (t: Table) => book[t] as unknown as Raw[]
  for (const t of TABLES) rows(t).forEach((r, i) => ids.set(`${t}/${r.id}`, i + 1))
  const out: Raw = { format: 'leftover-backup', version: 1, exportedAt: now }
  for (const t of TABLES) if (t !== 'settings') out[t] = rows(t).map(r => {
    const d: Raw = { ...r, id: ids.get(`${t}/${r.id}`) }
    for (const [f, to] of Object.entries(REFS[t] ?? {})) { const one = (v: unknown) => ids.get(`${to.replace('*', '')}/${v}`); d[f] = to.endsWith('*') ? ((r[f] as Id[] | undefined) ?? []).map(one).filter(x => x != null).join(',') : r[f] == null ? undefined : one(r[f]) }
    if (t === 'members' || t === 'txTags' || t === 'perks') delete d.id
    return { ...FILL[t], ...d }
  })
  const { id: _, ...s } = book.settings[0] ?? {} as never; out.settings = { incomeType: 'Salary', themeMode: 'SYSTEM', billReminders: true, voiceLanguage: 'en-IN', ...(s as object) }
  return JSON.stringify(out)
}
/** What the Android app insists on finding, for records made here without them. */
const FILL: Partial<Record<Table, Raw>> = { accounts: { archived: false }, transactions: { splitOthers: 0, excludeFromBudgets: false }, goals: { autoSave: true }, bills: { remindDaysBefore: 1, isSubscription: false, shared: false, archived: false } }
/** Puts a whole book in, in place of everything on this device. */
export const replaceAll = (s: Store, book: Book) => {
  const list: Parameters<Store['write']> = [], keep = new Set<string>()
  for (const t of TABLES) for (const r of book[t] as { id: Id }[]) { keep.add(`${t}/${r.id}`); list.push([t, r] as never) }
  for (const r of s.rows()) if (r.d && !keep.has(r.key)) list.push([r.t, r.id, null] as never)
  return s.write(...list)
}
