// Every panel in real Chrome. `npm run dev` in one window, then `npm run test:chrome`. Add a folder to keep pictures.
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

/** Every panel that opens over a page, at a small phone, a phone, a phone on its side, a tablet and a computer, light and dark. */
const p = await Device.make('Panels', 390, 844, true)
try {
  await p.cmd('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] })
  if (!process.env.ONLY || process.env.ONLY.includes('welcome')) for (const [w, h, size] of [[320, 568, 'small'], [390, 844, 'phone'], [844, 390, 'side'], [1440, 900, 'wide']].filter(x => !process.env.SIZES || process.env.SIZES.split(',').includes(x[2]))) {
    await p.cmd('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: 1, mobile: w < 900 }); const bad = []
    const look = async name => { await wait(100); const r = await p.js(`const W=innerWidth,wide=document.documentElement.scrollWidth>W+1,lum=c=>{const v=c.map(x=>{x/=255;return x<=.03928?x/12.92:((x+.055)/1.055)**2.4});return .2126*v[0]+.7152*v[1]+.0722*v[2]},rgb=x=>(x.match(/[\\d.]+/g)||[]).map(Number);const pale=[...document.querySelectorAll('.welcome *')].filter(e=>(e.matches('input,select')||[...e.childNodes].some(n=>n.nodeType===3&&n.textContent.trim()))&&e.tagName!=='OPTION'&&!e.closest(':disabled')).filter(e=>{let q=e,bg;while(q){const c=rgb(getComputedStyle(q).backgroundColor);if(c.length===3||c[3]===1){bg=c;break}q=q.parentElement}const a=lum(rgb(getComputedStyle(e).color).slice(0,3)),z=lum(bg.slice(0,3));return(Math.max(a,z)+.05)/(Math.min(a,z)+.05)<4.5}).map(e=>e.tagName+' '+(e.innerText||'').slice(0,20));return{wide,pale}`); if (r.wide || r.pale.length) bad.push([name, r]); await p.shot(`w-${size}-${name}`) }
    await p.open('/'); await look('hello'); await p.tap('I already have an account'); await look('signin'); await p.tap('I forgot my password'); await look('forgot'); await p.open('/'); await p.tap('Start'); await look('name'); await p.tap('Next'); await look('payday'); await p.tap('Next'); await look('money')
    check(`welcome is readable and fits, ${size}`, !bad.length, bad)
  }
  await p.cmd('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true })
  await p.open('/'); await p.tap('Start'); await p.fill('Your name', 'Asha'); await p.tap('Next'); await p.fill('Usual income', '52000'); await p.tap('Next'); await p.fill('In your main account', '25000'); await p.fill('Everyday budget', '14000'); await p.tap('Open Leftover'); await p.see('Recent entries')
  await p.tap('Type or say several'); await p.fill('What did you spend?', 'Chai 20, auto 120, zepto 640 yesterday, swiggy 1234567 and got salary 52000'); await p.see('Save 5 entries'); await p.tap('Save 5 entries')
  await p.open('/plan'); await p.tap('Add a bill'); await p.fill('Name', 'Electricity and maintenance for flat 40'); await p.fill('Amount', '123456.75'); await p.tap('Save bill'); await p.see('Electricity'); await p.tap('Add a goal'); await p.fill('Saving for', 'Goa trip'); await p.fill('Target', '20000'); await p.tap('Save goal'); await p.see('Goa trip')
  await p.open('/people'); await p.tap('Add a friend'); await p.fill('Name', 'Venkatanarasimharajuvaripeta R'); await p.fill('UPI id (optional)', 'venkat@okbank'); await p.tap('Save'); await p.see('Venkat'); await p.tap('Split a bill'); await p.fill('Total', '1001'); await p.fill('For', 'Dinner'); await p.tap('Venkat'); await p.tap('Save split'); await p.see('owes you'); await p.tap('Add a group'); await p.fill('Name', 'Flat 402'); await p.tap('Venkat'); await p.tap('Save group'); await p.see('Flat 402')
  await p.tap('Venkatanarasimharajuvaripeta R'); const person = await p.js('return location.pathname'); await p.open('/people'); await p.tap('Flat 402'); const group = await p.js('return location.pathname')
  const panels = [['add', '/', ['Add an entry']], ['transfer', '/', ['Add an entry', 'Income']], ['say', '/', ['Type or say several']], ['entry', '/money', ['Swiggy']], ['edit', '/money', ['Swiggy', 'Edit']], ['pay', '/plan', ['Paid']], ['bill', '/plan', ['Add a bill']], ['editbill', '/plan', ['Electricity and maintenance for flat 40']], ['goal', '/plan', ['Goa trip']], ['editgoal', '/plan', ['Goa trip', 'Edit goal']], ['budget', '/plan', ['Change']], ['category', '/categories', ['Eating out']], ['newcategory', '/categories', ['Add one']], ['account', '/accounts', ['Add an account']], ['card', '/accounts', ['Add an account', 'Credit card']], ['friend', '/people', ['Add a friend']], ['split', person, ['Split a bill']], ['group', '/people', ['Add a group']], ['settle', person, ['Settle up']], ['settleme', person, ['Settle up', 'I paid Venkat']], ['sharedbill', person, ['Dinner']], ['groupbill', group, ['Add a bill']], ['editgroup', group, ['Edit']], ['you', '/settings', ['Asha']], ['install', '/settings', ['Install the app']], ['wipe', '/settings', ['Delete everything here']]]
  const only = process.env.ONLY?.split(',')
  for (const [w, h, size] of [[320, 568, 'small'], [390, 844, 'phone'], [844, 390, 'side'], [820, 1180, 'tablet'], [1440, 900, 'wide']].filter(x => !process.env.SIZES || process.env.SIZES.split(',').includes(x[2]))) for (const theme of ['light', 'dark']) {
    await p.cmd('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: 1, mobile: w < 900 }); await p.js(`localStorage.setItem('leftover-theme','${theme}')`); const bad = []; await p.cmd('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] })
    for (const [name, path, taps] of panels.filter(x => !only || only.includes(x[0]))) {
      try { await p.open(path); for (const x of taps) await p.tap(x) } catch (e) { bad.push([name, String(e).slice(0, 90)]); continue } await wait(120)
      const r = await p.js(`const s=document.querySelector('.sheet');if(!s)return{gone:true};const b=s.getBoundingClientRect(),W=innerWidth,H=innerHeight,lum=c=>{const v=c.map(x=>{x/=255;return x<=.03928?x/12.92:((x+.055)/1.055)**2.4});return .2126*v[0]+.7152*v[1]+.0722*v[2]},rgb=x=>(x.match(/[\\d.]+/g)||[]).map(Number);
        const out=[...s.querySelectorAll('*')].filter(e=>{const r=e.getBoundingClientRect();return r.width&&(r.right>b.right+1||r.left<b.left-1)&&!e.closest('.shops')}).map(e=>(e.innerText||e.tagName).slice(0,24)).slice(0,4);
        const cut=[...s.querySelectorAll('button:not(.switch),.amount,h2,.field>span,.chip')].filter(e=>e.scrollWidth>e.clientWidth+2&&getComputedStyle(e).overflowX==='visible').map(e=>(e.innerText||'').slice(0,24)).slice(0,4);
        const small=[...s.querySelectorAll('button:not(.switch),input:not([type=checkbox]),select,label.pair')].filter(e=>{const r=e.getBoundingClientRect();return r.width&&(r.height<36||r.width<36)}).map(e=>(e.getAttribute('aria-label')||e.innerText||e.tagName).slice(0,24)).slice(0,4);
        const pale=[...s.querySelectorAll('*')].filter(e=>[...e.childNodes].some(n=>n.nodeType===3&&n.textContent.trim())&&!e.closest(':disabled')&&!e.classList.contains('none')).filter(e=>{let q=e,bg;while(q){const c=rgb(getComputedStyle(q).backgroundColor);if(c.length===3||c[3]===1){bg=c;break}q=q.parentElement}if(!bg)return false;const a=lum(rgb(getComputedStyle(e).color).slice(0,3)),z=lum(bg.slice(0,3)),k=(Math.max(a,z)+.05)/(Math.min(a,z)+.05);return k<4.5}).map(e=>e.innerText.slice(0,24)).slice(0,4);
        s.scrollTop=1e6;await new Promise(r=>setTimeout(r,40));const last=[...s.querySelectorAll('button')].pop().getBoundingClientRect(),reach=last.bottom<=H+1&&last.top>=0;s.scrollTop=0;const page=document.documentElement.scrollWidth>W+1?[document.documentElement.scrollWidth+' wide']:[];return{out,cut,small,pale,page,reach,fits:b.top>=-1&&b.bottom<=H+1&&b.left>=-1&&b.right<=W+1}`)
      if (r.gone) await p.shot(`gone-${size}-${theme}-${name}`)
      if (r.gone || r.out.length || r.cut.length || r.small.length || r.pale.length || !r.reach || !r.fits) bad.push([name, Object.fromEntries(Object.entries(r).filter(([k, v]) => k === 'reach' || k === 'fits' ? !v : v === true || v.length))])
      if (theme === 'light' ? size !== 'tablet' : size === 'phone' || size === 'wide') await p.shot(`s-${size}-${theme}-${name}`)
    }
    check(`panels fit, ${size} ${theme}`, !bad.length, bad); if (bad.length) for (const b of bad) console.log('      ' + JSON.stringify(b))
  }
  check('no errors in the console', !problems.length, problems)
} catch (e) { failed.push(String(e)); console.log('FAIL ', e) }
console.log(`${passed} passed, ${failed.length} failed`); chrome.kill(); await wait(400); rmSync(dir, { recursive: true, force: true, maxRetries: 5 }); process.exit(failed.length ? 1 : 0)
