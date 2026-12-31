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
export const fromInput = (s: string): Day | null => { const m = /^(\d{4})-(\d\d)-(\d\d)$/.exec(s); return m ? day(+m[1], +m[2], +m[3]) : null }

export interface Cycle { start: Day; end: Day; nextPayday: Day }
/** The pay cycle [n] falls in: from one payday to the day before the next. Short months use their last day. */
export const cycleFor = (payday: number, n: Day): Cycle => {
  const p = parts(n), here = occurrence(p.y, p.m, payday)
  const start = n < here ? occurrence(p.y, p.m - 1, payday) : here
  const s = parts(start), next = occurrence(s.y, s.m + 1, payday)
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
