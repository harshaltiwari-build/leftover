import { nameOf, open, seal, type Keys } from './crypto'
import { TABLES, type Table } from './types'

/** A record as this device holds it. [rev] is the server's number for the copy we last agreed on, 0 if it has never been there. */
export interface Row { key: string; t: Table; id: string; d: Record<string, unknown> | null; at: number; rev: number; dirty: boolean }
/** What gets sealed: the table, the id, the record (null once deleted) and when it was last changed. */
interface Sealed { t: Table; id: string; d: Record<string, unknown> | null; at: number }
export interface Change { name: string; base: number; blob: string }
export interface Remote { name: string; rev: number; blob: string }
export interface Reply { seq: number; done: { name: string; rev: number }[]; clash: Remote[]; epoch: string }
export interface Page { seq: number; more: boolean; rows: Remote[]; epoch: string }
/** The synced copy was started again on another device, so this one has to join it afresh with the new password. */
export class StartedAgain extends Error { constructor() { super('Sync was started again on another device.') } }
export interface Api { pull(since: number): Promise<Page>; push(changes: Change[]): Promise<Reply> }
export interface Local { rows(): Iterable<Row>; get(key: string): Row | undefined; put(rows: Row[], seq?: number): Promise<void>; seq(): number; epoch(): string | null; setEpoch(e: string): Promise<void> }

export const keyOf = (t: Table, id: string) => `${t}/${id}`
/** Two copies of one record: the later change wins. On a tie the server's copy does, so every device ends up with the same one. */
const newer = (mine: Sealed, theirs: Sealed) => mine.at > theirs.at
const BATCH = 200

/** Brings this device and the server to the same place. Safe to stop anywhere: whatever wasn't agreed is still marked to send. */
export const sync = async (local: Local, api: Api, keys: Keys): Promise<{ sent: number; got: number }> => {
  let got = 0, sent = 0
  const take = async (list: Remote[], seq?: number) => {
    const out: Row[] = []
    for (const r of list) {
      const s = await open<Sealed>(keys, r.name, r.blob)
      if (!TABLES.includes(s.t)) continue // From a newer Leftover: leave it on the server, untouched.
      const key = keyOf(s.t, s.id), mine = local.get(key)
      if (mine && mine.rev >= r.rev) continue
      if (mine?.dirty && newer(mine, s)) out.push({ ...mine, rev: r.rev })
      else { out.push({ key, t: s.t, id: s.id, d: s.d, at: s.at, rev: r.rev, dirty: false }); got++ }
    }
    if (out.length || seq != null) await local.put(out, seq)
  }
  for (let more = true; more;) { const p = await api.pull(local.seq())
    if (local.epoch() == null) await local.setEpoch(p.epoch); else if (local.epoch() !== p.epoch) throw new StartedAgain()
    await take(p.rows, p.seq); more = p.more }
  for (let round = 0; round < 1000; round++) {
    const mine = [...local.rows()].filter(r => r.dirty).slice(0, BATCH)
    if (!mine.length) break
    const names = new Map<string, Row>(), changes: Change[] = []
    let size = 0
    for (const r of mine) {
      const name = await nameOf(keys, r.t, r.id), blob = await seal(keys, name, { t: r.t, id: r.id, d: r.d, at: r.at } satisfies Sealed)
      if (changes.length && size + blob.length > 1_000_000) break
      size += blob.length; names.set(name, r); changes.push({ name, base: r.rev, blob })
    }
    const reply = await api.push(changes)
    if (reply.epoch !== local.epoch()) throw new StartedAgain()
    const agreed: Row[] = []
    for (const d of reply.done) {
      const was = names.get(d.name)!, now = local.get(was.key)!
      // Changed again while it was on its way: keep it marked, but remember what the server has.
      agreed.push({ ...now, rev: d.rev, dirty: now.at !== was.at || now.d !== was.d }); sent++
    }
    await local.put(agreed)
    if (reply.clash.length) await take(reply.clash)
    if (!reply.done.length && !reply.clash.length) throw new Error('Sync stopped: the server took nothing.')
  }
  return { sent, got }
}
