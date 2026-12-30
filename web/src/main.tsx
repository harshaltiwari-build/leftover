import { StrictMode, useCallback, useEffect, useMemo, useRef, useState, useSyncExternalStore, type ReactNode } from 'react'
import { createRoot } from 'react-dom/client'
import './ui/style.css'
import { Account } from './app/account'
import { Ledger } from './core/ledger'
import { today } from './core/dates'
import { browserDisk, Store, type Disk } from './core/store'
import { Add, Say } from './ui/add'
import { Ctx, Icon, type App } from './ui/bits'
import { MoneyPage, Reports, Today } from './ui/pages'
import { Accounts, CategoriesPage, Plan } from './ui/plan'
import { GroupPage, People, PersonPage } from './ui/people'
import { paint, SettingsPage, useKeep } from './ui/settings'
import { SyncPage } from './ui/sync'
import { Welcome } from './ui/welcome'

paint()
const TABS: [string, string, string][] = [['/', 'home', 'Today'], ['/money', 'list', 'Money'], ['/plan', 'pie', 'Plan'], ['/people', 'people', 'People']]
const tabOf = (p: string) => p === '/' ? '/' : /^\/(money|reports|accounts)/.test(p) ? '/money' : /^\/(plan|categories)/.test(p) ? '/plan' : /^\/(people|person|group)/.test(p) ? '/people' : /^\/(settings|sync)/.test(p) ? '/settings' : ''
const page = (p: string): ReactNode => { const [, a, id] = p.split('/'); return a === 'money' ? <MoneyPage /> : a === 'reports' ? <Reports /> : a === 'accounts' ? <Accounts /> : a === 'plan' ? <Plan /> : a === 'categories' ? <CategoriesPage /> : a === 'people' ? <People /> : a === 'person' ? <PersonPage id={id} /> : a === 'group' ? <GroupPage id={id} /> : a === 'settings' ? <SettingsPage /> : a === 'sync' ? <SyncPage /> : <Today /> }

const Root = ({ store, sync }: { store: Store; sync: Account }) => {
  const book = useSyncExternalStore(store.subscribe, store.snapshot), view = useSyncExternalStore(sync.subscribe, sync.snapshot)
  const [path, setPath] = useState(location.pathname), [sheet, setSheet] = useState<ReactNode>(null), [toast, setToast] = useState<{ text: string; undo?: () => Promise<unknown>; n: number }>(), [day, setDay] = useState(today)
  const l = useMemo(() => new Ledger(book, day, store.settings), [book, store, day]), up = useRef(false), leaving = useRef(0)
  useKeep()
  // A panel is one step in the browser's history, so the phone's back button closes it instead of leaving the page.
  const open = useCallback((s: ReactNode) => { if (leaving.current) { clearTimeout(leaving.current); leaving.current = 0 } else if (!up.current) history.pushState({ sheet: true }, ''); up.current = true; setSheet(<div key={Math.random()}>{s}</div>) }, [])
  const close = useCallback(() => { setSheet(null); if (up.current && !leaving.current) leaving.current = setTimeout(() => { leaving.current = 0; if (up.current) history.back() }, 0) as unknown as number }, [])
  const go = useCallback((to: string) => { clearTimeout(leaving.current); leaving.current = 0; setSheet(null); if (up.current) history.replaceState(null, '', to); else if (to !== location.pathname) history.pushState(null, '', to); up.current = false; setPath(to); scrollTo(0, 0) }, [])
  const say = useCallback((text: string, undo?: () => Promise<unknown>) => setToast({ text, undo, n: Math.random() }), [])
  useEffect(() => {
    const q = new URLSearchParams(location.search); if (q.size) history.replaceState(null, '', q.has('signed-in') ? '/sync' : location.pathname); if (q.has('signed-in')) setPath('/sync'); if (q.has('sign-in')) say('Signing in didn’t finish. Try again.'); if (q.has('add') && store.hasData) open(<Add />)
    const back = () => { up.current = history.state?.sheet === true && up.current; if (!up.current) setSheet(null); setPath(location.pathname) }, tick = () => setDay(today())
    addEventListener('popstate', back); addEventListener('visibilitychange', tick); const every = setInterval(tick, 60_000); return () => { removeEventListener('popstate', back); removeEventListener('visibilitychange', tick); clearInterval(every) }
  }, [])
  useEffect(() => { if (!toast) return; const t = setTimeout(() => setToast(undefined), toast.undo ? 6500 : 3500); return () => clearTimeout(t) }, [toast])
  const app: App = { store, sync, view, l, hidden: l.settings.hideBalances, path, go, open, close, toast: say }, tab = tabOf(path), ready = book.accounts.length > 0
  // On a computer: N adds an entry.
  useEffect(() => { const k = (e: KeyboardEvent) => { if (ready && !up.current && e.key.toLowerCase() === 'n' && !e.metaKey && !e.ctrlKey && !e.altKey && !/INPUT|TEXTAREA|SELECT/.test((e.target as HTMLElement).tagName)) { e.preventDefault(); open(<Add />) } }; addEventListener('keydown', k); return () => removeEventListener('keydown', k) }, [ready, open])
  return <Ctx.Provider value={app}>{ready ? <div className="app"><nav className="nav" aria-label="Main"><span className="brand"><img src="/icon.svg" alt="" />Leftover</span>
    {TABS.map(([to, icon, name], i) => <span key={to} style={{ display: 'contents' }}>{i === 2 && <span className="adds"><button aria-label="Add an entry" title="Add an entry (N)" onClick={() => open(<Add />)}><Icon n="plus" /></button><button aria-label="Type or say several" title="Type or say several" onClick={() => open(<Say />)}><Icon n="say" /></button></span>}<button className={`tab ${tab === to ? 'on' : ''}`} aria-current={tab === to ? 'page' : undefined} onClick={() => go(to)}><span><Icon n={icon} /></span>{name}</button></span>)}
    <button className={`tab wideonly ${tab === '/settings' ? 'on' : ''}`} aria-current={tab === '/settings' ? 'page' : undefined} onClick={() => go('/settings')}><span><Icon n="gear" /></span>Settings</button></nav><main className="page" key={path}>{page(path)}</main></div> : <Welcome />}
    {sheet}{toast && <div className="toast" role="status" key={toast.n}>{toast.text}{toast.undo && <button onClick={() => { const u = toast.undo!; setToast(undefined); void u().catch(() => say('That couldn’t be undone.')) }}>Undo</button>}</div>}</Ctx.Provider>
}

/** Tells other open tabs when something is saved, so they never work from old entries. */
const shared = (disk: Disk): [Disk, (f: () => void) => void] => { const c = new BroadcastChannel('leftover'), after = async <T,>(p: Promise<T>) => { const r = await p; c.postMessage(1); return r }; return [{ load: disk.load, save: (r, f) => after(disk.save(r, f)), clear: () => after(disk.clear()) }, f => { let t = 0; c.onmessage = () => { clearTimeout(t); t = setTimeout(f, 60) as unknown as number } }] }
const root = createRoot(document.getElementById('root')!)
try {
  const [disk, heard] = shared(browserDisk()), store = await new Store(disk).open(), sync = new Account(store)
  heard(() => void store.reload()); root.render(<StrictMode><Root store={store} sync={sync} /></StrictMode>); void sync.begin()
} catch { root.render(<main className="welcome"><div><h1>Leftover can’t save here</h1><p className="quiet">This browser is blocking storage, often because it’s a private window. Open Leftover in a normal window.</p></div></main>) }
if ('serviceWorker' in navigator && import.meta.env.PROD) void navigator.serviceWorker.register('/sw.js').catch(() => {})
