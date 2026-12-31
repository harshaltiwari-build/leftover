import type { Ledger } from './ledger'
import type { Tx } from './types'
import { dayOf } from './dates'
import { topicFor } from './guess'

/** Who turns up on a page, how they feel, and what brought them. The rules are the Android app's (domain/Casting.kt). */
export interface Cue { who: string; yay?: boolean; why: string }
export type Page = 'today' | 'money' | 'plan' | 'people'
const PAGES: Page[] = ['today', 'money', 'plan', 'people'], SOON = 2, JUST_NOW = 3

const BY_TOPIC: Record<string, string> = {
  food: 'pav', coffee: 'cutting', snacks: 'samosa', groceries: 'jhola', quick: 'jhola', shopping: 'jhola', clothes: 'jhola', dairy: 'dabba', produce: 'aam', ride: 'auto', fuel: 'auto', trip: 'safar', movies: 'tikat', streaming: 'tikat', games: 'tikat',
  party: 'dhol', gifts: 'potli', health: 'nariyal', fitness: 'nariyal', beauty: 'rang', learning: 'khata', phone: 'ring', power: 'bijli', home: 'tala', help: 'jhadu', bills: 'panchang', loans: 'panchang', insurance: 'panchang', investing: 'paudha', delivery: 'chitthi',
}
const forTopic = (title: string, category = '') => BY_TOPIC[topicFor(title, category) ?? '']
/** Gas, water and power are one kind of spend, but not one character. */
export const forBill = (name: string) => /\b(gas|lpg|cylinder|indane)/i.test(name) ? 'cylinder' : /\b(water|tanker)/i.test(name) ? 'nal' : forTopic(name, name) ?? 'panchang'

const forEntry = (l: Ledger, t: Tx): Cue => {
  const category = l.category(t.categoryId)?.name ?? '', name = t.merchant || category
  if (t.type === 'GOAL_SAVE') return { who: 'gullak', why: 'You put some money aside' }
  if (t.type === 'INCOME' || t.type === 'REPAYMENT' || t.type === 'REFUND') return { who: 'potli', yay: true, why: 'Money came in' }
  if (t.type === 'TRANSFER' || t.type === 'GOAL_WITHDRAW') return { who: 'batua', why: 'Money moved between your accounts' }
  if (t.type === 'SETTLE_OUT') return { who: 'chitthi', why: 'You paid a friend back' }
  return { who: forTopic(t.merchant, category) ?? 'parchi', why: name ? `Your latest was ${name}` : 'Your latest spend' }
}
/** Payments that are late or nearly due, the nearest first. */
const due = (l: Ledger): Cue[] => {
  const say = (n: number) => n < 0 ? 'is late' : n === 0 ? 'is due today' : n === 1 ? 'is due tomorrow' : `is due in ${n} days`
  const bills = l.book.bills.filter(b => !b.archived).map(b => ({ n: l.billDue(b) - l.today, who: forBill(b.name), name: b.name }))
  const cards = l.accounts.filter(a => a.type === 'CARD' && l.owed(a) > 0).flatMap(a => { const c = l.cardBill(a); return c && c.billed > 0 ? [{ n: c.due - l.today, who: 'swipe', name: a.name }] : [] })
  return [...bills, ...cards].filter(x => x.n <= SOON).sort((a, b) => a.n - b.n).map(x => ({ who: x.who, why: `${x.name} ${say(x.n)}` }))
}
const reached = (l: Ledger): Cue[] => l.book.goals.filter(g => !g.archived && g.target > 0 && l.goalSaved(g.id) >= g.target)
  .filter(g => l.book.transactions.some(t => t.goalId === g.id && t.type === 'GOAL_SAVE' && l.today - l.date(t) >= 0 && l.today - l.date(t) <= JUST_NOW)).map(g => ({ who: 'paudha', yay: true, why: `You reached ${g.name}` }))

const wanting = (l: Ledger, page: Page, hour: number): Cue[] => {
  const out: Cue[] = [], txs = l.book.transactions, used = txs.length > 0
  if (page === 'today') {
    let latest: Tx | undefined; for (const t of txs) if (l.date(t) === l.today && (!latest || t.occurredAt > latest.occurredAt)) latest = t
    if (used && !l.needsBalance && l.left.left < 0) out.push({ who: 'mirchi', why: 'You’re over until payday' })
    if (l.today === l.cycle.start && txs.some(t => l.date(t) < l.cycle.start)) out.push({ who: 'laddu', yay: true, why: 'It’s payday' })
    out.push(...reached(l), ...due(l)); if (latest) out.push(forEntry(l, latest))
    if (used && !latest && hour >= 19) out.push({ who: 'dabba', yay: true, why: 'Nothing spent today' })
    out.push({ who: 'penny', why: used ? 'An ordinary day' : 'Saying hello' })
  } else if (page === 'money') {
    // Only the first is where most went; the next ones step in when that character is already on Today.
    l.byCategory().forEach((x, i) => { const who = x.category && forTopic('', x.category.name); if (who) out.push({ who, why: `${i ? 'You spent on' : 'Most went to'} ${x.category!.name} this month` }) })
    out.push({ who: 'khata', why: used ? 'Keeping your entries' : 'Waiting for your first entry' })
  } else if (page === 'plan') {
    const over = l.categories.find(c => c.kind === 'EXPENSE' && !c.hidden && (c.budgetLimit ?? 0) > 0 && l.spent(c.id) > c.budgetLimit!); if (over) out.push({ who: 'mirchi', why: `${over.name} is over its limit` })
    out.push(...due(l), ...reached(l)); const near = l.book.goals.filter(g => !g.archived && g.target > 0).map(g => ({ g, n: l.goalSaved(g.id) / g.target })).filter(x => x.n >= .75 && x.n < 1).sort((a, b) => b.n - a.n)[0]
    if (near) out.push({ who: 'seedhi', why: `${near.g.name} is nearly there` }); out.push({ who: 'naksha', why: 'Nothing pressing' })
  } else {
    const nets = l.book.people.map(p => l.balanceWith(p.id)), owed = nets.filter(n => n > 0).reduce((a, n) => a + n, 0), owe = -nets.filter(n => n < 0).reduce((a, n) => a + n, 0), fresh = (ms: number) => { const n = l.today - dayOf(ms); return n >= 0 && n <= JUST_NOW }
    if (!owed && !owe && l.book.settlements.some(s => fresh(s.occurredAt))) out.push({ who: 'laddu', yay: true, why: 'Everyone’s square' }); else if (owe > owed) out.push({ who: 'chitthi', why: 'You owe a little' })
    if (l.book.expenses.some(e => e.groupId && fresh(e.occurredAt))) out.push({ who: 'dhol', why: 'A group has been busy' })
    out.push({ who: 'note', why: owed ? 'Remembering who owes you' : 'Nothing to chase' })
  }
  return out
}
/** One for each main page, never the same one twice. */
export const cast = (l: Ledger, hour: number): Record<Page, Cue> => {
  const taken = new Set<string>()
  return Object.fromEntries(PAGES.map(p => { const all = wanting(l, p, hour), cue = all.find(c => !taken.has(c.who)) ?? all[all.length - 1]; taken.add(cue.who); return [p, cue] })) as Record<Page, Cue>
}
