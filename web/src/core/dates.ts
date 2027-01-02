/** Days as whole numbers since 1 Jan 1970 (like Java's epoch day), so date sums never meet clocks or time zones. */
export type Day = number
const MS = 86_400_000
export const day = (y: number, m: number, d: number): Day => Math.round(Date.UTC(y, m - 1, d) / MS)
export const parts = (n: Day) => { const d = new Date(n * MS); return { y: d.getUTCFullYear(), m: d.getUTCMonth() + 1, d: d.getUTCDate(), w: d.getUTCDay() } }
/** The local calendar day of a moment. */
export const dayOf = (ms: number): Day => { const d = new Date(ms); return day(d.getFullYear(), d.getMonth() + 1, d.getDate()) }
export const today = (): Day => dayOf(Date.now())
/** A moment on [n] at the same time of day as [clock]. */
export const at = (n: Day, clock = Date.now()): number => { const p = parts(n), c = new Date(clock); return new Date(p.y, p.m - 1, p.d, c.getHours(), c.getMinutes(), c.getSeconds(), c.getMilliseconds()).getTime() }
export const monthLength = (y: number, m: number) => new Date(Date.UTC(y, m, 0)).getUTCDate()
/** Day [d] of a month, or its last day when the month is shorter. [m] may run past 12 or below 1. */
export const occurrence = (y: number, m: number, d: number): Day => {
  const yy = y + Math.floor((m - 1) / 12), mm = ((m - 1) % 12 + 12) % 12 + 1
  return day(yy, mm, Math.min(Math.max(d, 1), monthLength(yy, mm)))
}
export const plusMonths = (n: Day, k: number): Day => { const p = parts(n); return occurrence(p.y, p.m + k, p.d) }

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']
const DAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']
export const dayMonth = (n: Day) => { const p = parts(n); return `${p.d} ${MONTHS[p.m - 1]}` }
export const monthName = (n: Day) => MONTHS[parts(n).m - 1]
export const friendly = (n: Day, now = today()) => n === now ? 'Today' : n === now - 1 ? 'Yesterday' : n === now + 1 ? 'Tomorrow' : `${DAYS[parts(n).w]} ${dayMonth(n)}${parts(n).y === parts(now).y ? '' : ' ' + parts(n).y}`
export const toInput = (n: Day) => { const p = parts(n); return `${p.y}-${String(p.m).padStart(2, '0')}-${String(p.d).padStart(2, '0')}` }
/** "14:05" for a time box. */
export const toClock = (ms: number) => { const d = new Date(ms); return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}` }
/** "2:05 pm" */
export const clock = (ms: number) => new Date(ms).toLocaleTimeString('en-IN', { hour: 'numeric', minute: '2-digit', hour12: true }).toLowerCase()
/** A file that only gave the day puts its entries at exactly noon, which isn't when they happened. */
export const timeKnown = (t: { source: string; occurredAt: number }) => t.source !== 'IMPORT' || new Date(t.occurredAt).getHours() !== 12 || new Date(t.occurredAt).getMinutes() !== 0
/** That day at the time in a time box, or at the time it is now when it's empty. A moment still to come counts as now; the minute it already had keeps its [was]. */
export const atClock = (n: Day, text: string, was?: number, now = Date.now()): number => {
  const m = /^(\d\d):(\d\d)/.exec(text), p = parts(n)
  if (was != null && m && toClock(was) === `${m[1]}:${m[2]}`) return dayOf(was) === n ? was : at(n, was)
  const ms = m ? new Date(p.y, p.m - 1, p.d, +m[1], +m[2]).getTime() : at(n, now)
  return ms > now && dayOf(now) === n ? now : ms
}
export const fromInput = (s: string): Day | null => { const m = /^(\d{4})-(\d\d)-(\d\d)$/.exec(s); return m ? day(+m[1], +m[2], +m[3]) : null }

/** The last Monday to Friday of each month, kept as a payday past the 31st, the same as in the Android app. */
export const LAST_WORKING = 32
export const paydayIn = (y: number, m: number, payday: number): Day => {
  const d = occurrence(y, m, payday), w = parts(d).w
  return payday < LAST_WORKING ? d : w === 6 ? d - 1 : w === 0 ? d - 2 : d
}
export interface Cycle { start: Day; end: Day; nextPayday: Day }
/** The pay cycle [n] falls in: from one payday to the day before the next. Short months use their last day. */
export const cycleFor = (payday: number, n: Day): Cycle => {
  const p = parts(n), here = paydayIn(p.y, p.m, payday)
  const start = n < here ? paydayIn(p.y, p.m - 1, payday) : here
  const s = parts(start), next = paydayIn(s.y, s.m + 1, payday)
  return { start, end: next - 1, nextPayday: next }
}
export const inCycle = (c: Cycle, n: Day) => n >= c.start && n <= c.end
export const cycleDays = (c: Cycle) => c.end - c.start + 1
export const dayOfCycle = (c: Cycle, n: Day) => n - c.start + 1
export const daysToPayday = (c: Cycle, n: Day) => Math.max(1, c.nextPayday - n)
/** Starts from the payday itself, so a 31st payday stays the 31st after a short month. */
export const previousCycle = (payday: number, c: Cycle) => cycleFor(payday, c.start - 1)

/** The next due date not paid yet. With no payment recorded, one earlier this month counts as already handled. */
export const nextUnpaid = (dueDay: number, paidThrough: Day | undefined, now: Day): Day => {
  if (paidThrough == null) { const p = parts(now), here = occurrence(p.y, p.m, dueDay); return here < now ? occurrence(p.y, p.m + 1, dueDay) : here }
  const p = parts(paidThrough)
  for (let k = 0; ; k++) { const d = occurrence(p.y, p.m + k, dueDay); if (d > paidThrough) return d }
}
/** The same for a bill that skips months: its months are counted from [first], one day it falls on. */
export const nextUnpaidEvery = (every: number, first: Day, dueDay: number, paidThrough: Day | undefined, now: Day): Day => {
  const p = parts(first)
  for (let k = 0; ; k += every) { const d = occurrence(p.y, p.m + k, dueDay); if (paidThrough == null ? d >= now : d > paidThrough) return d }
}
export const EVERY: [number, string][] = [[1, 'Every month'], [2, 'Every 2 months'], [3, 'Every 3 months'], [6, 'Every 6 months'], [12, 'Every year']]
/** "Spent this month" when the month is a real one, else since payday. */
export const spentSince = (c: Cycle) => parts(c.start).d === 1 ? 'Spent this month' : 'Spent since payday'
