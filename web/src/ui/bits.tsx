import { createContext, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import type { Store } from '../core/store'
import type { Account as Sync, View } from '../app/account'
import type { Ledger } from '../core/ledger'
import { cast, type Page } from '../core/cast'
import { brandOf, emojiFor, logo, pictureOf, brandByKey, type Brand } from '../core/guess'
import { ME, type Id, type Tx } from '../core/types'
import { rupees } from '../core/money'

export interface App { store: Store; sync: Sync; view: View; l: Ledger; hidden: boolean; path: string; go: (to: string) => void; open: (s: ReactNode) => void; close: () => void; toast: (text: string, undo?: () => Promise<unknown>) => void }
export const Ctx = createContext<App>(null!)
export const useApp = () => useContext(Ctx)

const P: Record<string, string> = {
  home: 'M4 11l8-7 8 7v8a1.5 1.5 0 0 1-1.5 1.5h-4V15h-5v5.500h-4A1.500 1.500 0 0 1 4 19z', list: 'M5 3.500h14V21l-3-2-2 2-2-2-2 2-2-2-3 2zM8.500 8.500h7M8.500 12.500h7', pie: 'M12 3a9 9 0 1 0 9 9h-9zM15 3.500A8 8 0 0 1 20.500 9H15z', people: 'M9 11a3.500 3.500 0 1 0 0-7 3.500 3.500 0 0 0 0 7zM2.500 20c0-3.600 2.900-6 6.500-6s6.500 2.400 6.500 6M16 4.500a3.300 3.300 0 0 1 0 6.300M18 14.500c2.200.8 3.500 2.800 3.500 5.500',
  plus: 'M12 5v14M5 12h14', say: 'M4 5h16v11h-8.500L7 20v-4H4zM8 9h8M8 12.500h5', sync: 'M4 12a8 8 0 0 1 14-5.300L20 9M20 4v5h-5M20 12a8 8 0 0 1-14 5.300L4 15M4 20v-5h5', pen: 'M4 20h4L19.500 8.500l-4-4L4 16zM13.500 6.500l4 4', left: 'M15 5l-7 7 7 7', right: 'M9 5l7 7-7 7', eye: 'M2 12s3.600-6.500 10-6.500S22 12 22 12s-3.600 6.500-10 6.500S2 12 2 12zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z', noeye: 'M3 3l18 18M10 5.700A10 10 0 0 1 12 5.500C18.400 5.500 22 12 22 12a17 17 0 0 1-3 3.700M6.500 7.300A16 16 0 0 0 2 12s3.600 6.500 10 6.500c1.700 0 3.200-.4 4.500-1.100',
  gear: 'M12 15.500a3.500 3.500 0 1 0 0-7 3.500 3.500 0 0 0 0 7zM19.500 12c0-.5 0-1-.1-1.400l2-1.500-2-3.500-2.400 1a8 8 0 0 0-2.400-1.400L14.200 2.700h-4l-.4 2.500a8 8 0 0 0-2.400 1.400l-2.400-1-2 3.500 2 1.500a8 8 0 0 0 0 2.800l-2 1.500 2 3.500 2.400-1a8 8 0 0 0 2.400 1.400l.4 2.500h4l.4-2.500a8 8 0 0 0 2.400-1.400l2.400 1 2-3.500-2-1.500c.1-.4.1-.9.1-1.400z', x: 'M6 6l12 12M18 6L6 18', back: 'M9 5H21v14H9l-6-7zM12 9.500l5 5M17 9.500l-5 5', trash: 'M4 7h16M9 7V4h6v3M6.500 7l1 13h9l1-13', down: 'M12 4v12M7 11l5 5 5-5M5 20h14', share: 'M12 15V3M8 7l4-4 4 4M6 11H5v10h14V11h-1',
}
export const Icon = ({ n }: { n: string }) => <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={P[n]} /></svg>

export const TINT: Record<string, string> = { peach: '#FCE3D3', sand: '#F1EAD8', mint: '#DDF1E6', sky: '#DCEBF7', lavender: '#E4DDFB', pistachio: '#E3F0C9', rose: '#F8DDE6', butter: '#FBE9B7', grey: '#ECECE3', lime: '#D6F478' }
export const BrandTile = ({ b }: { b: Brand }) => { const src = logo(b); return <span className={`tile ${b.p ? 'pic' : 'mark'}`} style={{ background: b.t }}>{src ? <img src={src} alt="" loading="lazy" /> : <b style={{ fontSize: 11, color: b.t === '#FFFFFF' ? '#20251B' : '#fff' }}>{b.n}</b>}</span> }
/** The logo of the shop some words name, else the thing they name, else the category's own picture. */
export const Tile = ({ title, icon = 'other', color = 'grey' }: { title?: string; icon?: string; color?: string }) => {
  const b = brandOf(title) ?? (icon.startsWith('brand:') ? brandByKey(icon.slice(6)) : undefined); if (b) return <BrandTile b={b} />
  return <span className="tile tint" style={{ '--t': TINT[color] ?? TINT.grey } as React.CSSProperties}><span aria-hidden="true">{pictureOf(title) ?? emojiFor(icon)}</span></span>
}
/** The time something happened. Empty is now. */
export const Clock = ({ value, onChange }: { value: string; onChange: (v: string) => void }) => <Field label="Time"><input type="time" value={value} onChange={e => onChange(e.target.value)} /></Field>
export const Face = ({ name, color }: { name: string; color?: string }) => <span className="tile letter" style={{ background: TINT[color ?? 'sky'] ?? TINT.sky }} aria-hidden="true">{[...name.trim()][0]?.toUpperCase() ?? '?'}</span>
export const Buddy = ({ n, size = 74, yay }: { n: string; size?: number; yay?: boolean }) => { const [happy, set] = useState(!!yay); return <img className="who" src={`/who/${n}${happy ? '-yay' : ''}.webp`} width={size} height={size} alt="" onClick={() => { set(true); setTimeout(() => set(!!yay), 1400) }} style={{ objectFit: 'contain' }} /> }
export const Money = ({ v, signed, paise }: { v: number; signed?: boolean; paise?: boolean }) => <span className="num">{rupees(v, { hidden: useApp().hidden, signed, paise })}</span>

/** A panel over the page: up from the bottom on a phone, in the middle on a computer. */
export const Sheet = ({ title, children, buddy }: { title: string; children: ReactNode; buddy?: string }) => {
  const { close } = useApp(), ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    const was = document.activeElement as HTMLElement | null, el = ref.current!; if (!el.contains(document.activeElement)) el.focus()
    const key = (e: KeyboardEvent) => {
      if (e.key === 'Escape') close()
      if (e.key === 'Tab') { const all = [...el.querySelectorAll<HTMLElement>('button,input,select,textarea,a[href]')].filter(x => !x.hasAttribute('disabled') && x.offsetParent), first = all[0], last = all[all.length - 1]; if (e.shiftKey ? document.activeElement === first || document.activeElement === el : document.activeElement === last) { e.preventDefault(); (e.shiftKey ? last : first)?.focus() } }
    }
    addEventListener('keydown', key); document.body.style.overflow = 'hidden'; return () => { removeEventListener('keydown', key); document.body.style.overflow = ''; was?.focus?.() }
  }, [])
  return <div className="shade" onPointerDown={e => { if (e.target === e.currentTarget) close() }}><div className="sheet" ref={ref} role="dialog" aria-modal="true" aria-label={title} tabIndex={-1} style={{ outline: 'none' }}>
    <header><h2>{title}</h2>{buddy && <Buddy n={buddy} size={54} />}<button className="round" aria-label="Close" onClick={close}><Icon n="x" /></button></header>{children}</div></div>
}
export const Field = ({ label, children, help }: { label: string; children: ReactNode; help?: string }) => <label className="field"><span>{label}</span>{children}{help && <small className="quiet">{help}</small>}</label>
export const Rupee = ({ value, onChange, ...o }: { value: string; onChange: (s: string) => void } & Omit<React.InputHTMLAttributes<HTMLInputElement>, 'value' | 'onChange'>) => <input inputMode="decimal" autoComplete="off" placeholder="₹0" value={value} onChange={e => onChange(e.target.value.replace(/[^\d.,₹]/g, ''))} {...o} />
export const Chips = <T extends string>({ of, value, onPick, wrap, label }: { of: [T, ReactNode][]; value?: T; onPick: (v: T) => void; wrap?: boolean; label: string }) => <div className={`chips ${wrap ? 'wrap' : ''}`} role="group" aria-label={label}>{of.map(([k, t]) => <button type="button" key={k} className={`chip ${k === value ? 'on' : ''}`} aria-pressed={k === value} onClick={() => onPick(k)}>{t}</button>)}</div>
export const Switch = ({ on, set, label }: { on: boolean; set: (v: boolean) => void; label: string }) => <button type="button" role="switch" aria-checked={on} aria-label={label} className="switch" onClick={() => set(!on)} />
/** Leave [who] out on a page that has a character at the top already: one is enough. */
export const Empty = ({ who, children }: { who?: string; children: ReactNode }) => <div className="card empty">{who && <Buddy n={who} size={84} />}<p className="quiet">{children}</p></div>
/** A save button that waits for the save, can't be pressed twice, and says so if it fails. */
export const Save = ({ children, disabled, act, kind = '' }: { children: ReactNode; disabled?: boolean; act: () => Promise<unknown> | unknown; kind?: string }) => {
  const [busy, setBusy] = useState(false), [bad, setBad] = useState(''), live = useRef(true); useEffect(() => { live.current = true; return () => { live.current = false } }, [])
  return <>{bad && <p className="warn" role="alert">{bad}</p>}<button className={`btn wide ${kind}`} disabled={disabled || busy} onClick={async () => { setBusy(true); setBad(''); try { await act() } catch (e) { if (live.current) setBad(e instanceof TypeError ? 'You’re offline. Try again when you’re connected.' : e instanceof Error && e.message ? e.message : 'That didn’t save. Try again.') } finally { if (live.current) setBusy(false) } }}>{busy ? 'One moment…' : children}</button></>
}
/** Whoever suits a main page right now, worked out from what's going on. */
export const CueBuddy = ({ page, size = 60 }: { page: Page; size?: number }) => { const { l } = useApp(), hour = new Date().getHours(), c = useMemo(() => cast(l, hour), [l, hour])[page]; return <span title={c.why} style={{ flex: 'none' }}><Buddy key={c.who} n={c.who} size={size} yay={c.yay} /></span> }
export const Top = ({ title, back, buddy, cue, children, right }: { title: string; back?: string; buddy?: string; cue?: Page; children?: ReactNode; right?: ReactNode }) => { const { go } = useApp(); return <header className="top"><div className="row1">{back && <button className="round" aria-label="Back" onClick={() => go(back)}><Icon n="left" /></button>}<h1>{title}</h1>{cue ? <CueBuddy page={cue} /> : buddy && <Buddy n={buddy} size={56} />}{right}</div>{children}</header> }
export const nameOf = (l: Ledger, id: Id) => id === ME ? 'You' : l.book.people.find(p => p.id === id)?.name ?? 'Someone'
/** An entry's name, picture, and the sign its amount shows. */
export const describe = (l: Ledger, t: Tx) => {
  const c = l.category(t.categoryId), out = ['EXPENSE', 'SETTLE_OUT'].includes(t.type), moved = ['TRANSFER', 'GOAL_SAVE', 'GOAL_WITHDRAW'].includes(t.type)
  const what = t.type === 'TRANSFER' ? 'Transfer' : t.type === 'REFUND' ? 'Refund' : t.type === 'REPAYMENT' ? 'Paid you back' : t.type === 'SETTLE_OUT' ? 'You paid back' : t.type === 'GOAL_SAVE' ? 'Saved to goal' : t.type === 'GOAL_WITHDRAW' ? 'Taken from goal' : c?.name ?? 'Other'
  return { title: t.merchant || (moved ? `To ${l.account(t.toAccountId)?.name ?? 'another account'}` : c?.name ?? what), what, icon: moved ? 'transfer' : ['REPAYMENT', 'SETTLE_OUT'].includes(t.type) ? 'moneyback' : c?.icon ?? 'other', color: c?.color ?? 'grey', sum: moved ? t.amount : out ? -t.amount : t.amount, plus: !out && !moved, picture: !moved && !['REPAYMENT', 'SETTLE_OUT'].includes(t.type) }
}
