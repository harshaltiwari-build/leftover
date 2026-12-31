/**
 * Locks everything before it leaves the device. A random data key seals each record with AES-256-GCM. The password is stretched with
 * PBKDF2 and split in two: one half signs you in, the other locks the data key. The server gets the first half, the locked key and
 * sealed records under names it can't trace back. It never gets the password, or anything that would open a record.
 */
export interface Vault { v: 1; nonce: string; key: string }
export interface Keys { seal: CryptoKey; name: CryptoKey }
/** What a password (or recovery code) turns into: [auth] goes to the server, [wrap] stays here. */
interface Lock { auth: string; wrap: CryptoKey }
export interface Account { auth: string; vault: Vault; rauth: string; rvault: Vault }
type Raw = Uint8Array<ArrayBuffer>
export const ITERATIONS = 600_000
const enc = new TextEncoder(), dec = new TextDecoder()
export const b64 = (b: ArrayBuffer | Uint8Array) => { const u = b instanceof Uint8Array ? b : new Uint8Array(b); let s = ''; for (let i = 0; i < u.length; i += 8192) s += String.fromCharCode(...u.subarray(i, i + 8192)); return btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '') }
export const unb64 = (s: string) => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0))
const random = (n: number) => crypto.getRandomValues(new Uint8Array(n))
export class WrongPassword extends Error { constructor() { super('That password doesn’t open this account.') } }

/** The same address however it's typed. */
export const tidyEmail = (s: string) => s.trim().normalize('NFKC').toLowerCase()
const how = (info: string) => ({ name: 'HKDF', hash: 'SHA-256', salt: new Uint8Array(32), info: enc.encode(info) })
export const lockOf = async (email: string, secret: string, use: 'password' | 'recovery' = 'password', iterations = ITERATIONS): Promise<Lock> => {
  const salt = await crypto.subtle.digest('SHA-256', enc.encode(`leftover-account/1/${use}/${tidyEmail(email)}`)), typed = use === 'recovery' ? tidyCode(secret) : secret.normalize('NFKC')
  const bits = await crypto.subtle.deriveBits({ name: 'PBKDF2', hash: 'SHA-256', salt, iterations }, await crypto.subtle.importKey('raw', enc.encode(typed), 'PBKDF2', false, ['deriveBits']), 256)
  const base = await crypto.subtle.importKey('raw', bits, 'HKDF', false, ['deriveBits', 'deriveKey'])
  return { auth: b64(await crypto.subtle.deriveBits(how('leftover sign in'), base, 256)), wrap: await crypto.subtle.deriveKey(how('leftover wrap'), base, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']) }
}
const VAULT = enc.encode('leftover-vault/1')
export const lock = async (raw: Raw, l: Lock): Promise<Vault> => { const nonce = random(12); return { v: 1, nonce: b64(nonce), key: b64(await crypto.subtle.encrypt({ name: 'AES-GCM', iv: nonce, additionalData: VAULT }, l.wrap, raw)) } }
export const unlock = async (v: Vault, l: Lock): Promise<Raw> => {
  if (v.v !== 1) throw new Error('This account was made by a newer Leftover. Update and try again.')
  try { return new Uint8Array(await crypto.subtle.decrypt({ name: 'AES-GCM', iv: unb64(v.nonce), additionalData: VAULT }, l.wrap, unb64(v.key))) } catch { throw new WrongPassword() }
}
/** Two keys from the one secret: one seals records, one names them. Neither can be read back out of the browser. */
export const keysOf = async (raw: Raw): Promise<Keys> => {
  const base = await crypto.subtle.importKey('raw', raw, 'HKDF', false, ['deriveKey'])
  return {
    seal: await crypto.subtle.deriveKey(how('leftover seal'), base, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']),
    name: await crypto.subtle.deriveKey(how('leftover name'), base, { name: 'HMAC', hash: 'SHA-256', length: 256 }, false, ['sign']),
  }
}
// No I, L, O or U, so a code read off paper can't be mistyped into another one.
const LETTERS = '0123456789ABCDEFGHJKMNPQRSTVWXYZ'
export const newCode = () => [...random(25)].map((b, i) => (i && i % 5 === 0 ? '-' : '') + LETTERS[b & 31]).join('')
export const tidyCode = (s: string) => s.toUpperCase().replace(/O/g, '0').replace(/[IL]/g, '1').replace(/[^0-9A-Z]/g, '')
/** A new account, or a new start on an old one: fresh data key, locked once by the password and once by a recovery code. */
export const newAccount = async (email: string, password: string, iterations = ITERATIONS) => {
  const raw = random(32), code = newCode(), [p, r] = await Promise.all([lockOf(email, password, 'password', iterations), lockOf(email, code, 'recovery', iterations)])
  const account: Account = { auth: p.auth, vault: await lock(raw, p), rauth: r.auth, rvault: await lock(raw, r) }, keys = await keysOf(raw); raw.fill(0); return { account, code, keys }
}

/** The name a record goes by on the server. The same record gets the same name on every device; the server can't work back from it. */
export const nameOf = async (k: Keys, table: string, id: string) => b64(await crypto.subtle.sign('HMAC', k.name, enc.encode(`${table}/${id}`)))
/** The record's server name is bound in, so one sealed record can't be passed off as another. */
export const seal = async (k: Keys, name: string, value: unknown) => {
  const nonce = random(12), body = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv: nonce, additionalData: enc.encode(name) }, k.seal, enc.encode(JSON.stringify(value))))
  const out = new Uint8Array(12 + body.length); out.set(nonce); out.set(body, 12); return b64(out)
}
export const open = async <T>(k: Keys, name: string, blob: string): Promise<T> => {
  const b = unb64(blob); return JSON.parse(dec.decode(await crypto.subtle.decrypt({ name: 'AES-GCM', iv: b.slice(0, 12), additionalData: enc.encode(name) }, k.seal, b.slice(12)))) as T
}
