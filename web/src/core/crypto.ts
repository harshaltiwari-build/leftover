/**
 * Locks everything before it leaves the device. A random data key seals each record with AES-256-GCM; the passphrase, stretched
 * with PBKDF2, only wraps that key. The server gets the wrapped key, sealed records and ids it can't trace back, never the passphrase.
 */
export interface Vault { v: 1; salt: string; iterations: number; nonce: string; key: string }
export interface Keys { seal: CryptoKey; name: CryptoKey }
export const ITERATIONS = 600_000
const enc = new TextEncoder(), dec = new TextDecoder()
export const b64 = (b: ArrayBuffer | Uint8Array) => { const u = b instanceof Uint8Array ? b : new Uint8Array(b); let s = ''; for (let i = 0; i < u.length; i += 8192) s += String.fromCharCode(...u.subarray(i, i + 8192)); return btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '') }
export const unb64 = (s: string) => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0))
const random = (n: number) => crypto.getRandomValues(new Uint8Array(n))
export class WrongPassphrase extends Error { constructor() { super('That passphrase doesn’t match.') } }

const stretch = async (passphrase: string, salt: Uint8Array<ArrayBuffer>, iterations: number) => crypto.subtle.deriveKey(
  { name: 'PBKDF2', hash: 'SHA-256', salt, iterations }, await crypto.subtle.importKey('raw', enc.encode(passphrase.normalize('NFKC')), 'PBKDF2', false, ['deriveKey']),
  { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt'])
const header = (iterations: number) => enc.encode(`leftover-vault/1/${iterations}`)
/** Two keys from the one secret: one seals records, one names them. Neither can be read back out of the browser. */
const split = async (raw: Uint8Array<ArrayBuffer>): Promise<Keys> => {
  const base = await crypto.subtle.importKey('raw', raw, 'HKDF', false, ['deriveKey']), how = (info: string) => ({ name: 'HKDF', hash: 'SHA-256', salt: new Uint8Array(32), info: enc.encode(info) })
  return {
    seal: await crypto.subtle.deriveKey(how('leftover seal'), base, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']),
    name: await crypto.subtle.deriveKey(how('leftover name'), base, { name: 'HMAC', hash: 'SHA-256', length: 256 }, false, ['sign']),
  }
}
const wrap = async (raw: Uint8Array<ArrayBuffer>, passphrase: string, iterations: number): Promise<Vault> => {
  const salt = random(16), nonce = random(12), k = await stretch(passphrase, salt, iterations)
  return { v: 1, iterations, salt: b64(salt), nonce: b64(nonce), key: b64(await crypto.subtle.encrypt({ name: 'AES-GCM', iv: nonce, additionalData: header(iterations) }, k, raw)) }
}
const unwrap = async (v: Vault, passphrase: string) => {
  if (v.v !== 1 || v.iterations < 100_000 || v.iterations > 5_000_000) throw new Error('This account was made by a newer Leftover. Update and try again.')
  try { return new Uint8Array(await crypto.subtle.decrypt({ name: 'AES-GCM', iv: unb64(v.nonce), additionalData: header(v.iterations) }, await stretch(passphrase, unb64(v.salt), v.iterations), unb64(v.key))) }
  catch { throw new WrongPassphrase() }
}
export const newVault = async (passphrase: string, iterations = ITERATIONS) => { const raw = random(32), vault = await wrap(raw, passphrase, iterations), keys = await split(raw); raw.fill(0); return { vault, keys } }
export const openVault = async (v: Vault, passphrase: string) => { const raw = await unwrap(v, passphrase), keys = await split(raw); raw.fill(0); return keys }
export const changePassphrase = async (v: Vault, old: string, next: string, iterations = ITERATIONS) => { const raw = await unwrap(v, old), out = await wrap(raw, next, iterations); raw.fill(0); return out }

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
