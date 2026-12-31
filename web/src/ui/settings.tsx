import { useEffect, useRef, useState, useSyncExternalStore } from 'react'
import { readBackup, replaceAll, writeBackup } from '../core/convert'
import { cycleFor, friendly, LAST_WORKING, today } from '../core/dates'
import { parseRupees, toInput } from '../core/money'
import { Chips, Field, Icon, Rupee, Save, Sheet, Switch, Top, useApp } from './bits'

export type Theme = 'system' | 'light' | 'dark'
const wantsDark = matchMedia('(prefers-color-scheme: dark)')
export const theme = () => (localStorage.getItem('leftover-theme') ?? 'system') as Theme
export const paint = () => { const t = theme(), dark = t === 'dark' || (t === 'system' && wantsDark.matches); document.documentElement.dataset.theme = dark ? 'dark' : 'light'; document.querySelector('meta[name=theme-color]')?.setAttribute('content', dark ? '#1D1D1C' : '#20251B') }
wantsDark.addEventListener('change', paint)

// The browser offers installing once, early on; it's kept here until someone asks for it.
interface Offer extends Event { prompt(): Promise<unknown>; userChoice: Promise<{ outcome: string }> }
let offer: Offer | null = null; const ears = new Set<() => void>(), tell = () => ears.forEach(f => f())
addEventListener('beforeinstallprompt', e => { e.preventDefault(); offer = e as Offer; tell() }); addEventListener('appinstalled', () => { offer = null; tell() })
export const installed = () => matchMedia('(display-mode: standalone)').matches || (navigator as { standalone?: boolean }).standalone === true
const useOffer = () => useSyncExternalStore(f => { ears.add(f); return () => { ears.delete(f) } }, () => offer)
const where = () => { const u = navigator.userAgent, ios = /iPhone|iPad|iPod/.test(u) || (/Macintosh/.test(u) && navigator.maxTouchPoints > 1); return ios ? 'ios' : /Macintosh/.test(u) && /Safari/.test(u) && !/Chrome|Chromium|Edg|Firefox/.test(u) ? 'mac' : /Android/.test(u) ? 'android' : /Firefox/.test(u) ? 'firefox' : 'other' }
export const Install = () => {
  const can = useOffer(), { close } = useApp(), w = where(), step = (n: number, t: React.ReactNode) => <div className="item" style={{ minHeight: 56 }}><span className="tile letter" style={{ background: 'var(--lime)', width: 34, height: 34, fontSize: 15 }}>{n}</span><span style={{ flex: 1 }}>{t}</span></div>
  return <Sheet title="Install Leftover" buddy="nariyal"><p>It gets its own icon and window, and opens without internet.</p>
    {installed() ? <p className="note">You’re using the installed app already.</p> : can ? <Save act={async () => { await can.prompt(); await can.userChoice; offer = null; tell(); close() }}>Install</Save>
      : <div className="card" style={{ padding: '4px 16px' }}>{w === 'ios' ? <>{step(1, <>Tap <b>Share</b> in the browser’s bar.</>)}{step(2, <>Choose <b>Add to Home Screen</b>.</>)}{step(3, <>Tap <b>Add</b>. Open Leftover from its new icon.</>)}</>
        : w === 'mac' ? <>{step(1, <>In the menu bar, open <b>File</b>.</>)}{step(2, <>Choose <b>Add to Dock</b>, then <b>Add</b>.</>)}</>
        : w === 'android' ? <>{step(1, <>Open the browser’s <b>⋮</b> menu.</>)}{step(2, <>Tap <b>Install app</b> or <b>Add to Home screen</b>.</>)}</>
        : w === 'firefox' ? <p style={{ padding: '14px 0' }}>Firefox on a computer may not install web apps. Open this page in Chrome, Edge or Safari to install it, or keep it as a tab here.</p>
        : <>{step(1, <>Look for the <b>install</b> icon at the end of the address bar, or open the browser’s menu.</>)}{step(2, <>Choose <b>Install Leftover</b>.</>)}</>}</div>}
    {w === 'ios' && !installed() && <p className="quiet small">The Home Screen app keeps its own entries, apart from this browser tab. Turn on sync, or bring in a backup there, to carry these over.</p>}</Sheet>
}

export const SettingsPage = () => {
  const { l, store, go, open, view, toast } = useApp(), s = l.settings, [t, setT] = useState(theme()), file = useRef<HTMLInputElement>(null), [bad, setBad] = useState('')
  const row = (icon: string, name: string, about: string, act: () => void) => <button className="item" onClick={act}><span className="tile"><span style={{ width: 22 }}><Icon n={icon} /></span></span><span className="mid"><b>{name}</b><small className="quiet">{about}</small></span><span style={{ width: 18 }} className="quiet"><Icon n="right" /></span></button>
  const save = () => { const a = document.createElement('a'), url = URL.createObjectURL(new Blob([writeBackup(store.book)], { type: 'application/json' })); a.href = url; a.download = `leftover-backup-${new Date().toISOString().slice(0, 10)}.json`; a.click(); setTimeout(() => URL.revokeObjectURL(url), 10_000) }
  return <><Top title="Settings" back="/" buddy="penny" /><div className="body cols"><section><h2>You</h2>{row('gear', s.name || 'Your name', `Payday on the ${s.paydayDay >= LAST_WORKING ? 'last working day' : nth(s.paydayDay)}`, () => open(<You />))}{row('sync', 'Sync', view.state === 'off' ? 'Off. Everything stays in this browser.' : view.email, () => go('/sync'))}{row('down', installed() ? 'Installed' : 'Install the app', 'Mac, iPhone, Android or Windows', () => open(<Install />))}
      <div className="item"><span className="mid"><b>Hide amounts</b></span><Switch on={s.hideBalances} set={v => void store.write(['settings', { ...s, hideBalances: v }])} label="Hide amounts" /></div></section>
    <section><h2>Looks</h2><div style={{ padding: '12px 0 6px' }}><Chips<Theme> wrap label="Theme" of={[['system', 'Same as device'], ['light', 'Light'], ['dark', 'Dark']]} value={t} onPick={v => { localStorage.setItem('leftover-theme', v); setT(v); paint() }} /></div><h2 style={{ marginTop: 20 }}>Your things</h2>{row('list', 'Accounts', 'Bank, cash, cards', () => go('/accounts'))}{row('pie', 'Categories', 'Names, pictures and limits', () => go('/categories'))}</section>
    <section className="full"><h2>Backup</h2>{bad && <p className="warn" role="alert">{bad}</p>}{row('down', 'Save a backup', 'One file. It also opens in the Android app.', save)}{row('share', 'Bring in a backup', 'From the Android app or this one', () => file.current!.click())}<input ref={file} type="file" accept=".json,application/json" hidden onChange={async e => { const f = e.target.files?.[0]; e.target.value = ''; if (!f) return; setBad(''); try { const book = readBackup(await f.text()); open(<Bring n={book.transactions.length} act={async () => { const u = await replaceAll(store, book); toast('Backup brought in', u) }} />) } catch (x) { setBad(x instanceof Error ? x.message : 'That file can’t be read.') } }} />{row('trash', 'Delete everything here', 'Clears Leftover from this browser', () => open(<Wipe />))}</section>
    <p className="quiet small full">Leftover for the web {__VERSION__}. Free and open source, with no ads and no tracking. <a href="https://harshaltiwari-build.github.io/leftover/" target="_blank" rel="noreferrer">Get the Android app</a> · <a href="https://github.com/harshaltiwari-build/leftover" target="_blank" rel="noreferrer">See the code</a></p></div></>
}
declare const __VERSION__: string
export const nth = (n: number) => `${n}${n % 10 === 1 && n !== 11 ? 'st' : n % 10 === 2 && n !== 12 ? 'nd' : n % 10 === 3 && n !== 13 ? 'rd' : 'th'}`
const Bring = ({ n, act }: { n: number; act: () => Promise<unknown> }) => { const { close, store } = useApp(); return <Sheet title="Bring in this backup?" buddy="potli"><p>It has {n === 1 ? '1 entry' : `${n} entries`}.{store.hasData ? ' It takes the place of everything you have here now.' : ''}</p>{store.fact('keys') != null && <p className="warn">Sync is on, so this changes your other devices too.</p>}<Save act={async () => { await act(); close() }}>Bring it in</Save></Sheet> }
const Wipe = () => { const { store, sync, close, go, view } = useApp(), [sure, setSure] = useState(false); return <Sheet title="Delete everything here?" buddy="jhadu"><p>Every entry, account and setting in this browser goes, for good.</p>{view.state !== 'off' ? <p className="note">Your synced copy and other devices keep theirs.</p> : <p className="warn">Sync is off, so this is the only copy unless you saved a backup.</p>}<label className="pair" style={{ alignItems: 'center' }}><span>Yes, I’m sure</span><input type="checkbox" checked={sure} onChange={e => setSure(e.target.checked)} /></label><Save kind="bad" disabled={!sure} act={async () => { if (view.state !== 'off') await sync.signOut(); await store.empty(); close(); go('/') }}>Delete everything</Save></Sheet> }
const You = () => { const { l, store, close, toast } = useApp(), s = l.settings, [name, setName] = useState(s.name), [day, setDay] = useState(s.paydayDay), [income, setIncome] = useState(s.usualIncome ? toInput(s.usualIncome) : ''), p = income ? parseRupees(income) : 0; return <Sheet title="You" buddy="penny"><Field label="Name"><input value={name} maxLength={30} onChange={e => setName(e.target.value)} /></Field><div className="two"><Field label="Payday"><PaydaySelect value={day} set={setDay} /></Field><Field label="Usual income"><Rupee value={income} onChange={setIncome} /></Field></div><PaydayNote value={day} /><Save disabled={p == null} act={async () => { const u = await store.write(['settings', { ...s, name: name.trim(), paydayDay: day, usualIncome: p! }]); close(); toast('Saved', u) }}>Save</Save></Sheet> }
export const PaydaySelect = ({ value, set }: { value: number; set: (n: number) => void }) => <select value={value} onChange={e => set(+e.target.value)}>{Array.from({ length: 31 }, (_, i) => <option key={i} value={i + 1}>{nth(i + 1)}</option>)}<option value={LAST_WORKING}>Last working day</option></select>
/** Which day a payday that moves about falls on next. */
export const PaydayNote = ({ value }: { value: number }) => value < LAST_WORKING ? null : <p className="quiet">The last Monday to Friday of every month. The next one is {friendly(cycleFor(value, today()).nextPayday)}. Bank holidays aren’t counted.</p>
/** Asks the browser not to clear entries to save space. */
export const useKeep = () => useEffect(() => { void navigator.storage?.persist?.().catch(() => {}) }, [])
