import { useEffect, useMemo, useState } from 'react'
import { type Id, type Kind, type Tx } from '../core/types'
import { at, atClock, fromInput, toClock, toInput as dateInput, today } from '../core/dates'
import { calculate, parseRupees, rupees, toInput } from '../core/money'
import { brandOf, guess, popular, readSentence } from '../core/guess'
import { deleteEntry, entry } from '../core/ops'
import { Clock, describe, Field, Icon, Money, Rupee, Save, Sheet, Tile, useApp } from './bits'

type Mode = Kind | 'TRANSFER'
const lastAccount = 'leftover-account'
/** Where the money comes from: what you used last, else the first bank or cash account. */
export const usual = (accounts: { id: Id; type: string }[]) => { const was = localStorage.getItem(lastAccount); return (accounts.find(a => a.id === was) ?? accounts.find(a => a.type === 'BANK' || a.type === 'CASH') ?? accounts[0])?.id ?? '' }

export const Add = () => {
  const { store, l, close, toast } = useApp()
  const [mode, setMode] = useState<Mode>('EXPENSE'), [sum, setSum] = useState(''), [title, setTitle] = useState(''), [chosen, setChosen] = useState<Id>(), [account, setAccount] = useState(() => usual(l.accounts)), [to, setTo] = useState<Id>(''), [date, setDate] = useState(dateInput(today())), [time, setTime] = useState(() => toClock(Date.now())), [timed, setTimed] = useState(false)
  const amount = calculate(sum), auto = mode === 'TRANSFER' ? undefined : guess(title, mode, l.categories, l.book.transactions), category = chosen ?? auto?.id, days = fromInput(date), others = l.accounts.filter(a => a.id !== account)
  // The shops used most come first, then popular ones.
  const shops = useMemo(() => { const n = new Map<string, number>(); for (const t of l.book.transactions) if (t.type === 'EXPENSE' && t.merchant && brandOf(t.merchant)) n.set(t.merchant, (n.get(t.merchant) ?? 0) + 1); return [...new Set([...[...n].sort((a, b) => b[1] - a[1]).map(([m]) => m), ...popular.map(b => b.n)])].slice(0, 12) }, [l])
  const press = (k: string) => setSum(s => k === '⌫' ? s.slice(0, -1) : /[+−×÷]/.test(k) ? (!s ? s : /[+−×÷]$/.test(s) ? s.slice(0, -1) + k : s + k) : k === '.' ? (/\.\d*$/.test(s) ? s : /\d$/.test(s) ? s + '.' : s + '0.') : /\.\d\d$/.test(s) || s.length > 22 ? s : s.replace(/(^|[+−×÷])0$/, '$1') + k)
  const save = async () => {
    const t = entry({ type: mode, amount: amount!, accountId: account, merchant: title.trim(), occurredAt: atClock(days!, timed ? time : ''), ...(mode === 'TRANSFER' ? { toAccountId: to || others[0]?.id } : { categoryId: category }) })
    localStorage.setItem(lastAccount, account); const undo = await store.write(['transactions', t]); close(); toast(`Saved ${rupees(t.amount, { paise: true })}`, undo)
  }
  // On a computer the amount can be typed, whatever has the focus, except inside a text box.
  useEffect(() => { const type = (e: KeyboardEvent) => { if (/INPUT|SELECT|TEXTAREA/.test((e.target as HTMLElement).tagName) || e.metaKey || e.ctrlKey) return; const k = ({ '*': '×', '/': '÷', '-': '−', Backspace: '⌫' } as Record<string, string>)[e.key] ?? e.key; if (/^[\d.+−×÷⌫]$/.test(k)) { e.preventDefault(); press(k) } }; addEventListener('keydown', type); return () => removeEventListener('keydown', type) }, [])
  return <Sheet title="Add"><div className="stack" style={{ gap: 18 }}>
    <div className="chips wrap" role="group" aria-label="Kind">{([['EXPENSE', 'Expense'], ['INCOME', 'Income'], ['TRANSFER', 'Transfer']] as [Mode, string][]).map(([k, n]) => <button key={k} className={`chip ${k === mode ? 'on' : ''}`} aria-pressed={k === mode} disabled={k === 'TRANSFER' && l.accounts.length < 2} onClick={() => { setMode(k); setChosen(undefined) }}>{n}</button>)}</div>
    <div><div className={`amount ${sum ? '' : 'none'}`} aria-live="polite">₹{sum || '0'}</div>{amount && /[+−×÷]/.test(sum) ? <p className="quiet" style={{ textAlign: 'center' }}>= {rupees(amount, { paise: true })}</p> : mode === 'EXPENSE' && <p className="quiet small" style={{ textAlign: 'center' }}>Left until payday: <Money v={l.left.left - (amount ?? 0)} /></p>}</div>
    {mode === 'EXPENSE' && <div className="shops">{shops.map(s => <button key={s} className={s === title ? 'on' : ''} aria-pressed={s === title} onClick={() => { setTitle(s === title ? '' : s); setChosen(undefined) }}><Tile title={s} />{s.split(' ')[0]}</button>)}</div>}
    <div className="keys">{['7', '8', '9', '÷', '4', '5', '6', '×', '1', '2', '3', '−', '.', '0', '⌫', '+'].map(k => <button key={k} className={`key ${/[+−×÷]/.test(k) ? 'op' : ''}`} aria-label={k === '⌫' ? 'Delete' : k === '−' ? 'Minus' : k === '×' ? 'Times' : k === '÷' ? 'Divided by' : k === '+' ? 'Plus' : k} onClick={() => press(k)}>{k === '⌫' ? <span style={{ width: 25 }}><Icon n="back" /></span> : k}</button>)}</div>
    {mode !== 'TRANSFER' && <Field label={mode === 'INCOME' ? 'From' : 'Where or what'}><input value={title} onChange={e => { setTitle(e.target.value); setChosen(undefined) }} placeholder={mode === 'INCOME' ? 'Salary' : 'Swiggy, auto, chai'} maxLength={60} /></Field>}
    {mode !== 'TRANSFER' && <Categories kind={mode} value={category} onPick={setChosen} />}
    <div className={mode === 'TRANSFER' ? 'two' : ''}><Field label={mode === 'INCOME' ? 'Into' : 'From account'}><select value={account} onChange={e => setAccount(e.target.value)}>{l.accounts.map(a => <option key={a.id} value={a.id}>{a.name}</option>)}</select></Field>
      {mode === 'TRANSFER' && <Field label="To account"><select value={to || others[0]?.id} onChange={e => setTo(e.target.value)}>{others.map(a => <option key={a.id} value={a.id}>{a.name}</option>)}</select></Field>}</div>
    <div className="two"><Field label="Day"><input type="date" value={date} max={dateInput(today() + 366)} onChange={e => setDate(e.target.value)} /></Field><Clock value={time} onChange={v => { setTime(v); setTimed(true) }} /></div>
    <Save kind="last" disabled={!amount || !account || days == null} act={save}>{amount ? `Save ${rupees(amount, { paise: true })}` : 'Enter an amount'}</Save>
  </div></Sheet>
}
export const Categories = ({ kind, value, onPick }: { kind: Kind; value?: Id; onPick: (id: Id) => void }) => {
  const { l } = useApp()
  return <div className="chips wrap" role="group" aria-label="Category">{l.categories.filter(c => c.kind === kind && (!c.hidden || c.id === value)).map(c => <button key={c.id} className={`chip ${c.id === value ? 'on' : ''}`} aria-pressed={c.id === value} onClick={() => onPick(c.id)}>{c.name}</button>)}</div>
}

/** One line, several entries: typed, or spoken with the keyboard's microphone. */
export const Say = () => {
  const { store, l, close, toast } = useApp(), [text, setText] = useState('')
  const said = readSentence(text), account = usual(l.accounts)
  return <Sheet title="Say it" buddy="dhol"><Field label="What did you spend?" help="Type it, or tap the microphone on your keyboard and speak. Hindi works too."><textarea rows={3} autoFocus value={text} onChange={e => setText(e.target.value)} placeholder="Chai 20, auto 120" /></Field>
    {said.length > 0 && <div className="card" style={{ padding: '4px 16px' }}>{said.map((s, i) => { const c = guess(s.title, s.kind, l.categories, l.book.transactions); return <div className="item" key={i}><Tile title={s.title} icon={c?.icon} color={c?.color} /><span className="mid"><b>{s.title || c?.name}</b><small className="quiet">{c?.name}{s.daysAgo ? ' · Yesterday' : ''}</small></span><span className="amt">{s.kind === 'INCOME' ? '+' : '−'}{rupees(s.amount, { paise: true })}</span></div> })}</div>}
    <Save disabled={!said.length || !account} act={async () => { const undo = await store.write(...said.map(s => ['transactions', entry({ type: s.kind, amount: s.amount, accountId: account, categoryId: guess(s.title, s.kind, l.categories, l.book.transactions)?.id, merchant: s.title, occurredAt: at(today() - s.daysAgo), source: 'VOICE' })] as ['transactions', Tx])); close(); toast(said.length > 1 ? `Saved ${said.length} entries` : 'Saved', undo) }}>{said.length > 1 ? `Save ${said.length} entries` : 'Save'}</Save></Sheet>
}

export const Entry = ({ id }: { id: Id }) => {
  const { store, l, close, toast } = useApp(), t = l.book.transactions.find(x => x.id === id)
  const [edit, setEdit] = useState(false), [amount, setAmount] = useState(t ? toInput(t.amount) : ''), [title, setTitle] = useState(t?.merchant ?? ''), [note, setNote] = useState(t?.note ?? ''), [category, setCategory] = useState(t?.categoryId), [account, setAccount] = useState(t?.accountId ?? ''), [date, setDate] = useState(t ? dateInput(l.date(t)) : ''), [time, setTime] = useState(t ? toClock(t.occurredAt) : '')
  if (!t) return <Sheet title="Entry"><p>This entry was deleted on another device.</p></Sheet>
  const d = describe(l, t), split = l.book.expenses.some(e => e.transactionId === t.id) || !!t.partOf || l.book.transactions.some(x => x.partOf === t.id), simple = !split && ['EXPENSE', 'INCOME', 'REFUND'].includes(t.type), paise = parseRupees(amount), days = fromInput(date)
  if (edit) return <Sheet title="Edit entry"><Field label="Amount"><Rupee value={amount} onChange={setAmount} disabled={!simple} /></Field>{!simple && <p className="note small">This amount belongs to a split or a payment, so it can’t be changed on its own.</p>}
    <Field label="Where or what"><input value={title} maxLength={60} onChange={e => setTitle(e.target.value)} /></Field>{['EXPENSE', 'INCOME', 'REFUND'].includes(t.type) && <Categories kind={t.type === 'INCOME' ? 'INCOME' : 'EXPENSE'} value={category} onPick={setCategory} />}
    <Field label="Account"><select value={account} disabled={!simple} onChange={e => setAccount(e.target.value)}>{l.book.accounts.filter(a => !a.archived || a.id === t.accountId).map(a => <option key={a.id} value={a.id}>{a.name}</option>)}</select></Field>
    <div className="two"><Field label="Day"><input type="date" value={date} onChange={e => setDate(e.target.value)} /></Field><Clock value={time} onChange={setTime} /></div>
    <Field label="Note"><input value={note} maxLength={300} onChange={e => setNote(e.target.value)} /></Field>
    <Save disabled={!paise || days == null} act={async () => { const undo = await store.write(['transactions', { ...t, amount: paise!, merchant: title.trim(), note: note.trim(), categoryId: category, accountId: account, occurredAt: atClock(days!, time || toClock(t.occurredAt), t.occurredAt) }]); close(); toast('Changed', undo) }}>Save changes</Save></Sheet>
  return <Sheet title={d.title}><div style={{ display: 'grid', justifyItems: 'center', gap: 8 }}><Tile title={d.picture ? t.merchant : undefined} icon={d.icon} color={d.color} /><div className="amount"><Money v={d.sum} signed={d.plus} paise /></div>{!!t.splitOthers && <p className="quiet">Your part: <Money v={t.amount - t.splitOthers} paise /></p>}</div>
    <div className="card" style={{ padding: '4px 16px' }}>{([['Kind', d.what], ['Account', l.account(t.accountId)?.name], ['To', l.account(t.toAccountId)?.name], ['When', new Date(t.occurredAt).toLocaleString('en-IN', { day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit' })], ['Note', t.note]] as [string, string | undefined][]).filter(([, v]) => v).map(([k, v]) => <div className="item pair" key={k} style={{ minHeight: 48 }}><span className="quiet">{k}</span><span style={{ overflowWrap: 'anywhere' }}>{v}</span></div>)}</div>
    <div className="two"><button className="btn plain" onClick={() => setEdit(true)}><span style={{ width: 19 }}><Icon n="pen" /></span>Edit</button><button className="btn bad" onClick={async () => { const undo = await deleteEntry(store, t); close(); toast('Deleted', undo) }}><span style={{ width: 19 }}><Icon n="trash" /></span>Delete</button></div></Sheet>
}
