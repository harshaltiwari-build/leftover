import data from './words.json'
import type { Category, Kind, Tx } from './types'
import { parseRupees } from './money'

export interface Brand { k: string; n: string; w: string[]; t: string; p?: number; s?: number }
const brands = data.brands as Brand[], longest = <T,>(a: [string, T][]) => a.sort((x, y) => y[0].length - x[0].length)
const brandWords = longest(brands.flatMap(b => b.w.map(w => [w, b] as [string, Brand]))), thingWords = longest((data.things as [string, string][]).flatMap(([e, w]) => w.split('|').map(x => [x, e] as [string, string])))
const plain = (s: string, keep = '') => ` ${s.toLowerCase().replace(/’/g, "'").replace(new RegExp(`[^\\p{L}\\p{M}\\p{N}${keep}]+`, 'gu'), ' ').trim()} `
/** The shop or app some words name. Whole words only, so "Olive" isn't Ola, and the longest wins, so "Uber Eats" isn't Uber. */
export const brandOf = (s = ''): Brand | undefined => { const b = brands.find(x => x.n === s.trim()); if (b) return b; const t = plain(s, ".'"); return brandWords.find(([w]) => t.includes(` ${w} `))?.[1] }
/** The picture for an everyday thing: "auto" gets the rickshaw. */
export const pictureOf = (s = '') => { const t = plain(s); return thingWords.find(([w]) => t.includes(` ${w} `))?.[1] }
export const brandByKey = (k: string) => brands.find(b => b.k === k)
export const logo = (b: Brand) => b.p ? `/brands/${b.k}.webp` : b.s ? `/brands/${b.k}.svg` : null
export const emojiFor = (icon: string) => (data.icons as Record<string, string>)[icon] ?? (/\p{Extended_Pictographic}/u.test(icon) ? icon : '📦')
export const popular = ['swiggy', 'zomato', 'blinkit', 'zepto', 'uber', 'ola', 'rapido', 'amazon', 'flipkart', 'myntra', 'bigbasket', 'starbucks'].map(k => brandByKey(k)!)

const topicOf = (s: string) => {
  const has = (t: Record<string, string>, key: string) => Object.keys(t).find(k => t[k].split(' ').includes(key)), b = brandOf(s), byShop = b && has(data.byBrand, b.k); if (byShop) return byShop
  const p = pictureOf(s); return p && has(data.byPicture, p)
}
const INCOME = [['salary', 'Salary'], ['client', 'Freelance'], ['freelance', 'Freelance'], ['invoice', 'Freelance'], ['pocket', 'Pocket money'], ['allowance', 'Pocket money'], ['gift', 'Gift']]
const wordsOf = (s: string) => plain(s).trim().split(' ')
/** "grocer" fits Groceries; "tea." with a stop must be the whole word. */
const fits = (name: string, token: string) => token.split('-').every(t => wordsOf(name).some(w => t.endsWith('.') ? w === t.slice(0, -1) : w.startsWith(t)))
/** What kind of thing a spend is, from its own name, or else from its category's. Each topic lists its closest names first, so the soonest wins. */
export const topicFor = (title: string, category = '') => topicOf(title) ?? topicOf(category) ?? (category ? Object.entries(data.topics as Record<string, string>).map(([t, w]) => ({ t, n: w.split(' ').findIndex(x => fits(category, x)) })).filter(x => x.n >= 0).sort((a, b) => a.n - b.n)[0]?.t : undefined)
/** What you chose for the same name last time wins; then the shop or thing it names; then Other. */
export const guess = (title: string, kind: Kind, categories: Category[], history: Tx[]): Category | undefined => {
  const mine = categories.filter(c => c.kind === kind && !c.hidden), name = title.trim().toLowerCase()
  if (name) {
    let last: Tx | undefined; for (const t of history) if (t.type === kind && t.categoryId && !t.partOf && t.merchant.trim().toLowerCase() === name && (!last || t.occurredAt > last.occurredAt)) last = t
    const c = last && mine.find(x => x.id === last.categoryId); if (c) return c
    if (kind === 'INCOME') { const w = INCOME.find(([x]) => name.includes(x)), m = w && mine.find(x => x.name === w[1]); if (m) return m }
    const topic = kind === 'EXPENSE' ? topicOf(title) : undefined
    for (const token of (data.topics as Record<string, string>)[topic ?? '']?.split(' ') ?? []) { const m = mine.filter(x => fits(x.name, token)).sort((a, b) => wordsOf(a.name).length - wordsOf(b.name).length)[0]; if (m) return m }
  }
  return mine.find(c => c.name === (kind === 'INCOME' ? 'Other income' : 'Other')) ?? mine[0]
}

export interface Said { amount: number; title: string; kind: Kind; daysAgo: number }
const TENS: Record<string, number> = { k: 1e3, thousand: 1e3, hazaar: 1e3, hazar: 1e3, hundred: 100, sau: 100, lakh: 1e5, lac: 1e5 }
const FILLER = new Set('spent paid bought gave got received rs rupee rupees rupaye inr on for at to the a an of in by from with using via i my me ka ke ki ko pe par mein se diye diya liye kharch hua today aaj yesterday kal'.split(' '))
const PRICE = /\d[\d,]*(?:\.\d{1,2})?(?:\s*(?:k|thousand|hazaar|hazar|hundred|sau|lakh|lac)(?![\p{L}\p{M}]))?/giu
const dayIn = (t: string) => / (day before yesterday|parso) /.test(t) ? 2 : / (yesterday|kal) /.test(t) ? 1 : / (today|aaj) /.test(t) ? 0 : undefined
const spaced = (s: string) => ` ${s.toLowerCase().replace(/₹|\brs\.?(?=\s|\d)/g, ' ').replace(/[,.](?=\s|$)/g, ' ').replace(/\s+/g, ' ').trim()} `
const hasPrice = (s: string) => /\d/.test(s)
/** Speech often comes without commas: "dinner 840 auto 120". Very small numbers are how many ("2 coffees"), not prices. */
const cut = (s: string): string[] => {
  const prices = [...s.matchAll(PRICE)].filter(m => Number(m[0].replace(/[^\d.]/g, '')) >= 5); if (prices.length < 2) return [s]
  const first = /[\p{L}\p{M}]/u.test(s.slice(0, prices[0].index)), at = first ? prices.slice(0, -1).map(m => m.index + m[0].length) : prices.slice(1).map(m => m.index)
  return [0, ...at].map((x, i) => s.slice(x, at[i] ?? s.length))
}
/** "Chai 20, auto 120" as entries. Works on what's typed, or spoken with the keyboard's own microphone. Without any price there is no entry. */
export const readSentence = (input: string): Said[] => {
  const text = input.replace(/[०-९]/g, d => String(d.charCodeAt(0) - 0x966)).replace(/कल/g, 'kal').replace(/आज/g, 'aaj').trim(), parts: string[] = []; let waiting = ''
  // A part with no price stays with its neighbour: "chai and samosa 50" is one entry.
  for (const p of text.split(/(?<!\d),|,(?!\d)|[;\n+]|\s(?:and|aur|then|phir)\s/i).flatMap(cut).map(x => x.trim()).filter(Boolean)) { if (hasPrice(p)) { parts.push(waiting ? `${waiting} ${p}` : p); waiting = '' } else if (parts.length && !waiting && dayIn(spaced(p)) !== undefined) parts[parts.length - 1] += ` ${p}`; else waiting += `${waiting ? ' ' : ''}${p}` }
  // A day said first covers everything after it; anywhere else it's about its own entry.
  const lead = /^(day before yesterday|yesterday|parso|kal)\b/i.exec(text), leading = lead ? dayIn(spaced(lead[0])) : undefined
  return parts.flatMap(part => {
    const t = spaced(part), prices = [...t.matchAll(PRICE)], m = prices.sort((a, b) => Number(b[0].replace(/[^\d.]/g, '')) - Number(a[0].replace(/[^\d.]/g, '')))[0]; if (!m) return []
    const unit = /[a-z]+/.exec(m[0])?.[0] ?? '', amount = parseRupees(String(Math.round(Number(m[0].replace(/[^\d.]/g, '')) * (TENS[unit] ?? 1) * 100) / 100)); if (!amount) return []
    const rest = part.replace(/₹/g, ' ').replace(/day before yesterday|\bparso\b/gi, ' ').trim().split(/\s+/).filter(w => /[\p{L}]/u.test(w) && !/^\d[\d,.]*k?$/i.test(w) && !FILLER.has(w.toLowerCase().replace(/[.,!?]+$/, '')) && !(w.toLowerCase() in TENS)).join(' ').replace(/[.,!?]+$/, '').slice(0, 60)
    return [{ amount, title: rest ? rest[0].toUpperCase() + rest.slice(1) : '', kind: / (got|received|salary|credited|earned|income|mila|mile|aaye|freelance|bonus|stipend) /.test(t) ? 'INCOME' as const : 'EXPENSE' as const, daysAgo: dayIn(t) ?? leading ?? 0 }]
  })
}
