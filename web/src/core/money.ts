export const HIDDEN = '₹ ••••'
const group = (n: number) => { const s = String(n); if (s.length <= 3) return s; return s.slice(0, -3).replace(/\B(?=(\d\d)+$)/g, ',') + ',' + s.slice(-3) }
/** 123456700 paise reads "₹12,34,567". Rounded to the rupee unless [paise] is set. */
export const rupees = (p: number, o: { paise?: boolean; signed?: boolean; hidden?: boolean } = {}) => {
  if (o.hidden) return HIDDEN
  const a = Math.abs(p), body = o.paise && a % 100 ? `${group(Math.floor(a / 100))}.${String(a % 100).padStart(2, '0')}` : group(Math.floor((a + 50) / 100))
  return (p < 0 ? '−₹' : o.signed && p > 0 ? '+₹' : '₹') + body
}
export const toInput = (p: number) => p % 100 ? (p / 100).toFixed(2) : String(p / 100)
/** What someone typed, in paise. Null when it isn't an amount above zero and up to ₹100 crore. */
export const parseRupees = (s: string): number | null => {
  const t = s.replace(/[₹,\s]/g, ''); if (!/^\d+(\.\d{0,2})?$|^\.\d{1,2}$/.test(t)) return null
  const [a, b = ''] = t.split('.'), p = Number(a || 0) * 100 + Number((b + '00').slice(0, 2))
  return p > 0 && p <= 1e11 ? p : null
}
/** The keypad's sums, such as "120+45×2", with × and ÷ first. Null when unfinished or not above zero. */
export const calculate = (s: string): number | null => {
  const t = s.match(/\d+(?:\.\d*)?|[+−×÷]/g); if (!t || t.join('') !== s || /[+−×÷]$/.test(s)) return null
  const nums: number[] = [], ops: string[] = []
  for (const x of t) {
    if (/\d/.test(x)) { let n = Number(x); const o = ops[ops.length - 1]; if (nums.length === ops.length && (o === '×' || o === '÷')) { ops.pop(); const l = nums.pop()!; if (o === '÷' && !n) return null; n = o === '×' ? l * n : l / n } nums.push(n) }
    else { if (nums.length !== ops.length + 1) return null; ops.push(x) }
  }
  if (nums.length !== ops.length + 1) return null
  const r = Math.round(nums.slice(1).reduce((a, n, i) => ops[i] === '+' ? a + n : a - n, nums[0]) * 100)
  return r > 0 && r <= 1e11 ? r : null
}
export const floorRupee = (p: number) => Math.floor(p / 100) * 100
