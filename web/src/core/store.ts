import { emptyBook, TABLES, type Book, type Id, type Settings, type Table, type Tables } from './types'
import { keyOf, type Local, type Row } from './sync'

/** Where rows are kept between visits. The browser's own database in the app; memory in tests. */
export interface Disk { load(): Promise<{ rows: Row[]; facts: Record<string, unknown> }>; save(rows: Row[], facts?: Record<string, unknown>): Promise<void>; clear(): Promise<void> }
export const memoryDisk = (): Disk => { const rows = new Map<string, Row>(), facts: Record<string, unknown> = {}; return { load: async () => ({ rows: [...rows.values()], facts: { ...facts } }), save: async (r, f) => { r.forEach(x => rows.set(x.key, x)); Object.assign(facts, f) }, clear: async () => { rows.clear(); for (const k in facts) delete facts[k] } } }
export const browserDisk = (name = 'leftover'): Disk => {
  const db = new Promise<IDBDatabase>((ok, no) => { const r = indexedDB.open(name, 1); r.onupgradeneeded = () => { r.result.createObjectStore('rows', { keyPath: 'key' }); r.result.createObjectStore('facts') }; r.onsuccess = () => ok(r.result); r.onerror = () => no(r.error) })
  const run = async <T>(mode: IDBTransactionMode, work: (rows: IDBObjectStore, facts: IDBObjectStore) => () => T): Promise<T> => { const t = (await db).transaction(['rows', 'facts'], mode, { durability: 'strict' }); const out = work(t.objectStore('rows'), t.objectStore('facts')); return new Promise((ok, no) => { t.oncomplete = () => ok(out()); t.onerror = t.onabort = () => no(t.error) }) }
  return {
    load: () => run('readonly', (rows, facts) => { const r = rows.getAll(), k = facts.getAllKeys(), v = facts.getAll(); return () => ({ rows: r.result as Row[], facts: Object.fromEntries(k.result.map((x, i) => [String(x), v.result[i]])) }) }),
    save: (list, f) => run('readwrite', (rows, facts) => { list.forEach(x => rows.put(x)); for (const [k, v] of Object.entries(f ?? {})) v === undefined ? facts.delete(k) : facts.put(v, k); return () => undefined }),
    clear: () => run('readwrite', (rows, facts) => { rows.clear(); facts.clear(); return () => undefined }),
  }
}

type Write = { [T in Table]: [T, Tables[T]] | [T, Id, null] }[Table]
export const DEFAULT_SETTINGS: Settings = { id: 'settings', name: '', paydayDay: 1, incomeType: 'Salary', usualIncome: 0, monthlyBudget: 0, hideBalances: false }
export const newId = () => crypto.randomUUID()

/** Every record on this device. A change is on disk before the page says it's saved, and marked to send if sync is on. */
export class Store implements Local {
  private map = new Map<string, Row>()
  private facts: Record<string, unknown> = {}
  private _book: Book = emptyBook()
  private listeners = new Set<() => void>()
  /** Called after a change made here, not one that arrived by sync. */
  onChange?: () => void
  constructor(private disk: Disk, private clock: () => number = Date.now) {}
  private wrote = 0
  /** Another tab changed something: read it all again, unless this tab saved in the meantime, when that has to be read too. */
  async reload() { let n; do { n = this.wrote; const s = await this.disk.load(); if (n === this.wrote) { this.map = new Map(s.rows.map(r => [r.key, r])); this.facts = s.facts } } while (n !== this.wrote); this.rebuild() }
  async open() { const s = await this.disk.load(); s.rows.forEach(r => this.map.set(r.key, r)); this.facts = s.facts; this.rebuild(); return this }

  get book() { return this._book }
  get settings(): Settings { return { ...DEFAULT_SETTINGS, ...this._book.settings[0] } }
  subscribe = (f: () => void) => { this.listeners.add(f); return () => { this.listeners.delete(f) } }
  snapshot = () => this._book
  private rebuild() {
    const b = emptyBook()
    for (const r of this.map.values()) if (r.d) (b[r.t] as unknown[]).push(r.d)
    this._book = b; this.listeners.forEach(f => f())
  }
  private stamp(before?: Row) { return Math.max(this.clock(), (before?.at ?? 0) + 1) }

  /** Saves several records as one: all of them, or none. A null deletes. Returns what undoes it. */
  async write(...list: Write[]): Promise<() => Promise<void>> {
    const rows = new Map<string, Row>(), before: Write[] = []
    for (const w of list) {
      const t = w[0], id = w.length === 3 ? w[1] : (w[1] as { id: Id }).id, d = w.length === 3 ? null : clean(w[1] as object), key = keyOf(t, id), old = this.map.get(key)
      before.unshift((old?.d ? [t, old.d] : [t, id, null]) as Write)
      rows.set(key, { key, t, id, d, at: this.stamp(old), rev: old?.rev ?? 0, dirty: true })
    }
    this.wrote++; await this.disk.save([...rows.values()]); this.wrote++; rows.forEach((r, k) => this.map.set(k, r)); this.rebuild(); this.onChange?.()
    return async () => { await this.write(...before) }
  }

  fact<T>(k: string) { return this.facts[k] as T | undefined }
  async setFacts(f: Record<string, unknown>) { this.wrote++; await this.disk.save([], f); this.wrote++; for (const [k, v] of Object.entries(f)) if (v === undefined) delete this.facts[k]; else this.facts[k] = v }

  rows() { return this.map.values() }
  get(key: string) { return this.map.get(key) }
  seq() { return this.fact<number>('seq') ?? 0 }
  epoch() { return this.fact<string>('epoch') ?? null }
  setEpoch(epoch: string) { return this.setFacts({ epoch }) }
  async put(rows: Row[], seq?: number) {
    const f = seq == null ? undefined : { seq }
    // Something may have been changed here while the reply was on its way; that newer change stays.
    const keep = rows.filter(r => { const now = this.map.get(r.key); return !now?.dirty || r.dirty || now.at <= r.at })
    this.wrote++; await this.disk.save(keep, f); this.wrote++; Object.assign(this.facts, f); keep.forEach(r => this.map.set(r.key, r)); if (keep.length) this.rebuild()
  }
  /** Before joining a synced copy: everything here counts as new to it. With [yielding], settings and starter categories
   *  give way to the synced ones, so a fresh set-up here never overwrites limits and names chosen on another device. */
  async rejoin(epoch: string, yielding = false) {
    const rows = [...this.map.values()].map(r => ({ ...r, rev: 0, dirty: true, at: yielding && (r.t === 'settings' || r.id.startsWith('start-')) ? 1 : r.at })), f = { seq: 0, epoch }
    await this.disk.save(rows, f); Object.assign(this.facts, f); rows.forEach(r => this.map.set(r.key, r))
  }
  /** Drops this device's records (not the synced ones), keeping how it's signed in when [facts] is given. */
  async empty(facts: Record<string, unknown> = {}) { await this.disk.clear(); this.map.clear(); this.facts = {}; await this.setFacts(facts); this.rebuild() }
  get hasData() { return this._book.accounts.length > 0 || this._book.transactions.length > 0 }
  get waiting() { let n = 0; for (const r of this.map.values()) if (r.dirty) n++; return n }
}
/** Without empty fields, so the same record always looks the same. */
const clean = (o: object) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined && v !== null))
export const tableNames = TABLES
