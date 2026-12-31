// Every page on a computer, in real Chrome: do things line up? `npm run dev` in one window, then `npm run test:chrome`. Add a folder to keep pictures.
import { spawn } from 'node:child_process'; import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'; import { tmpdir } from 'node:os'; import { join } from 'node:path'
const at = process.env.SERVER ?? 'http://localhost:8799', pictures = process.argv[2], dir = mkdtempSync(join(tmpdir(), 'leftover-chrome-')); if (pictures) mkdirSync(pictures, { recursive: true })
const chrome = spawn(process.env.CHROME ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', ['--headless=new', `--user-data-dir=${dir}`, '--remote-debugging-port=0', '--no-first-run', '--hide-scrollbars', ...(process.env.RESOLVE ? [`--host-resolver-rules=MAP ${process.env.RESOLVE}`] : []), '--disable-renderer-backgrounding', '--disable-backgrounding-occluded-windows', '--disable-background-timer-throttling', 'about:blank'], { stdio: ['ignore', 'ignore', 'pipe'] })
const wait = ms => new Promise(r => setTimeout(r, ms)), address = await new Promise((ok, no) => { let s = ''; chrome.stderr.on('data', d => { s += d; const m = /ws:\/\/\S+/.exec(s); if (m) ok(m[0]) }); chrome.on('exit', () => no(new Error('Chrome didn’t start'))) })
const ws = new WebSocket(address); await new Promise(r => { ws.onopen = r }); let n = 0; const waiting = new Map(), heard = new Map()
ws.onmessage = e => { const m = JSON.parse(e.data); if (m.id) { const [ok, no] = waiting.get(m.id); waiting.delete(m.id); m.error ? no(new Error(m.error.message)) : ok(m.result) } else heard.get(m.sessionId)?.(m) }
const send = (method, params = {}, sessionId) => new Promise((ok, no) => { waiting.set(++n, [ok, no]); ws.send(JSON.stringify({ id: n, method, params, sessionId })) })
const all = []; let passed = 0; const failed = [], problems = []
const check = (what, ok, got) => { if (ok) { passed++; console.log(`  ok  ${what}`) } else { failed.push(what); console.log(`FAIL  ${what}${got === undefined ? '' : `\n      got: ${JSON.stringify(got)?.slice(0, 400)}`}`) } }

/** One browser with its own storage and cookies: a device. */
class Device {
  static async make(name, width, height, mobile) {
    const d = new Device(), { browserContextId } = await send('Target.createBrowserContext'), { targetId } = await send('Target.createTarget', { url: 'about:blank', browserContextId }); d.name = name
    d.id = (await send('Target.attachToTarget', { targetId, flatten: true })).sessionId; d.offline = false
    heard.set(d.id, m => { if (m.method === 'Runtime.exceptionThrown') problems.push(`${name}: ${m.params.exceptionDetails.exception?.description ?? m.params.exceptionDetails.text}`); if (m.method === 'Log.entryAdded' && m.params.entry.level === 'error' && m.params.entry.source !== 'network') problems.push(`${name}: ${m.params.entry.text}`) })
    for (const x of ['Page', 'Runtime', 'Log', 'Network']) await d.cmd(`${x}.enable`)
    await d.cmd('Emulation.setFocusEmulationEnabled', { enabled: true }); await d.cmd('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 2, mobile }); all.push(d); return d
  }
  cmd(method, params) { return send(method, params, this.id) }
  async js(s) { const r = await this.cmd('Runtime.evaluate', { expression: `(async()=>{${s}})()`, awaitPromise: true, returnByValue: true }); if (r.exceptionDetails) throw new Error(`${this.name}: ${r.exceptionDetails.exception?.description}`); return r.result.value }
  async open(path) { await this.cmd('Page.navigate', { url: at + path }); await this.see(() => true); await wait(350) }
  text() { return this.js(`return document.body?.innerText ?? ''`) }
  /** Waits for the page to say something, for as long as 15 seconds. */
  async see(what, ms = 15000) { const ok = typeof what === 'string' ? t => t.includes(what) : what instanceof RegExp ? t => what.test(t) : what; for (const end = Date.now() + ms; Date.now() < end; await wait(60)) { const t = await this.text().catch(() => ''); if (t && ok(t)) return true } return false }
  /** Real mouse clicks and typing, where the button really is, so a covered or disabled one fails. */
  async tap(words, within = 'body') {
    await this.cmd('Page.bringToFront') // Chrome holds animations still in a tab that's behind another
    for (const end = Date.now() + 6000; ; await wait(80)) {
      const p = await this.js(`const w=${JSON.stringify(words)},r=[...document.querySelectorAll('.sheet').length?document.querySelector('.sheet').querySelectorAll('button,input,select,textarea,label'):document.querySelector(${JSON.stringify(within)}).querySelectorAll('button,input,select,textarea,label')],n=e=>(e.getAttribute('aria-label')||e.innerText||'').trim();const e=r.find(e=>e.tagName!=='LABEL'&&n(e)===w)||r.find(e=>e.tagName!=='LABEL'&&n(e).startsWith(w))||r.find(e=>e.tagName==='BUTTON'&&n(e).split('\\n').some(l=>l.trim()===w))||r.find(e=>e.tagName==='LABEL'&&n(e).startsWith(w))?.querySelector('input,select,textarea');if(!e||e.disabled)return null;e.scrollIntoView({block:'center'});await new Promise(r=>setTimeout(r,60));const b=e.getBoundingClientRect(),x=b.x+Math.min(b.width/2,120),y=b.y+b.height/2,top=document.elementFromPoint(x,y);return e.contains(top)||top?.contains(e)?{x,y}:null`)
      if (p) { for (const type of ['mousePressed', 'mouseReleased']) await this.cmd('Input.dispatchMouseEvent', { type, ...p, button: 'left', clickCount: 1 }); await wait(140); return }
      if (Date.now() > end) throw new Error(`${this.name}: nothing to tap called “${words}”. The page says: ${(await this.text()).slice(0, 700).replace(/\n+/g, " | ")}`)
    }
  }
  async fill(label, value) { await this.tap(label); await this.js(`document.activeElement.select?.()`); await this.cmd('Input.insertText', { text: value }); await wait(40) }
  async key(key) { for (const type of ['keyDown', 'keyUp']) await this.cmd('Input.dispatchKeyEvent', { type, key, code: key, windowsVirtualKeyCode: { Escape: 27, Enter: 13 }[key] ?? key.toUpperCase().charCodeAt(0), text: type === 'keyDown' && key.length === 1 ? key : undefined }); await wait(200) }
  async net(on) { this.offline = !on; await this.cmd('Network.emulateNetworkConditions', { offline: !on, latency: 0, downloadThroughput: -1, uploadThroughput: -1 }); await this.js(`dispatchEvent(new Event(${on ? "'online'" : "'offline'"}))`) }
  async shot(name) { if (pictures) writeFileSync(join(pictures, `${name}.png`), Buffer.from((await this.cmd('Page.captureScreenshot')).data, 'base64')) }
}


const p = await Device.make('Desk', 1440, 900, false)
try {
  await p.cmd('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] })
  await p.open('/'); await p.tap('Start'); await p.fill('Your name', 'Asha'); await p.tap('Next'); await p.fill('Usual income', '52000'); await p.tap('Next'); await p.fill('In your main account', '25000'); await p.fill('Everyday budget', '14000'); await p.tap('Open Leftover'); await p.see('Recent entries')
  await p.tap('Type or say several'); await p.fill('What did you spend?', 'Chai 20, auto 120, zepto 640 yesterday, swiggy 410, uber 230, starbucks 380, petrol 500 yesterday and got salary 52000'); await p.see('Save 8 entries'); await p.tap('Save 8 entries')
  await p.open('/plan'); for (const [n, a] of [['Rent', '12000'], ['Netflix', '649'], ['Wi-Fi', '799']]) { await p.tap('Add a bill'); await p.fill('Name', n); await p.fill('Amount', a); await p.tap('Save bill'); await p.see(n) }
  for (const [n, a] of [['Goa trip', '20000'], ['New phone', '45000']]) { await p.tap('Add a goal'); await p.fill('Saving for', n); await p.fill('Target', a); await p.tap('Save goal'); await p.see(n) } await p.tap('Goa trip'); await p.fill('Amount', '5000'); await p.tap('Add money'); await p.see('25%')
  await p.open('/people'); for (const n of ['Rohan', 'Meera']) { await p.tap('Add a friend'); await p.fill('Name', n); await p.tap('Save'); await p.see(n) } await p.tap('Split a bill'); await p.fill('Total', '1200'); await p.fill('For', 'Dinner'); await p.tap('Rohan'); await p.tap('Save split'); await p.see('owes you'); await p.tap('Add a group'); await p.fill('Name', 'Flat 402'); await p.tap('Rohan'); await p.tap('Meera'); await p.tap('Save group'); await p.see('Flat 402')
  await p.tap('Rohan'); const person = await p.js('return location.pathname'); await p.open('/people'); await p.tap('Flat 402'); const group = await p.js('return location.pathname'); await p.tap('Add a bill'); await p.fill('Total', '900'); await p.fill('For', 'Groceries'); await p.tap('Save split'); await p.see('Groceries')
  const pages = ['/', '/money', '/reports', '/accounts', '/plan', '/categories', '/people', person, group, '/settings', '/sync'], name = x => x.split('/')[1] || 'today'
  const shoot = async (tag, w, h, theme, list = pages) => { await p.cmd('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: 1, mobile: w < 800 }); await p.js(`localStorage.setItem('leftover-theme','${theme}')`); const bad = []
    for (const x of list) { await p.open(x); await wait(80)
      // Every block starts and ends on the same lines as the dark header above it, and nothing is cut or pokes out.
      const r = await p.js(`const W=innerWidth,out=[];if(document.documentElement.scrollWidth>W+1)out.push('page is '+document.documentElement.scrollWidth+' wide');if(W<900)return out;const t=document.querySelector('.top').getBoundingClientRect(),k=[...document.querySelectorAll('.body>*')].map(e=>[e,e.getBoundingClientRect()]).filter(([,r])=>r.width);for(const[e,r]of k)if(r.left<t.left-.6||r.right>t.right+.6)out.push('pokes out: '+e.innerText.slice(0,20));const b=[...document.querySelectorAll('.body section,.body .card')].filter(e=>!e.parentElement.closest('section')).map(e=>[e,e.getBoundingClientRect()]),mid=(t.left+t.right)/2;for(const[e,r]of b){if(Math.abs(r.left-t.left)>.6&&Math.abs(r.left-mid-12)>.6)out.push('left edge off by '+(r.left-t.left).toFixed(1)+': '+e.innerText.slice(0,20));if(Math.abs(r.right-t.right)>.6&&Math.abs(r.right-mid+12)>.6&&!e.closest('.narrow'))out.push('right edge off: '+e.innerText.slice(0,20))}return out`)
      if (r.length) bad.push([x, r]); await p.shot(`${tag}-${name(x)}`) } check(`every page lines up, ${tag}`, !bad.length, bad) }
  if (!process.env.QUICK) { await shoot('d-dark', 1440, 900, 'dark'); await shoot('d-laptop', 1100, 720, 'light'); await shoot('d-big', 1920, 1080, 'light'); await shoot('d-edge', 900, 700, 'light'); await shoot('d-phone', 390, 844, 'light') }
  await shoot('d', 1440, 900, 'light')
  if (at.includes('localhost')) { // signed in, with an account only on this computer
    await p.open('/sync'); await p.fill('Email', `desk${Date.now()}@example.com`); await p.fill('Password', 'four plain little words'); await p.tap('Create account and sync'); await p.see('Save your recovery code'); await p.tap('I’ve saved it'); await p.see('Synced'); await p.see('This device'); await shoot('d-in', 1440, 900, 'light', ['/sync'])
  }
  check('no errors in the console', !problems.length, problems)
} catch (e) { failed.push(String(e)); console.log('FAIL ', e) }
console.log(`${passed} passed, ${failed.length} failed`); chrome.kill(); await wait(400); rmSync(dir, { recursive: true, force: true, maxRetries: 5 }); process.exit(failed.length ? 1 : 0)
