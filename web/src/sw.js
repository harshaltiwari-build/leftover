// Opens the app from this device first, so it starts at once and works offline. Sync calls always go to the network.
const SHELL = 'shell-__V__', PICTURES = 'pictures-1', FILES = __FILES__
addEventListener('install', e => e.waitUntil(caches.open(SHELL).then(c => c.addAll(FILES.map(f => new Request(f, { cache: 'reload' })))).then(() => skipWaiting())))
addEventListener('activate', e => e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k !== SHELL && k !== PICTURES).map(k => caches.delete(k)))).then(() => clients.claim())))
addEventListener('fetch', e => {
  const u = new URL(e.request.url)
  if (e.request.method !== 'GET' || u.origin !== location.origin || u.pathname.startsWith('/api/')) return
  if (e.request.mode === 'navigate') { e.respondWith(caches.match('/', { cacheName: SHELL }).then(r => r ?? fetch(e.request))); return }
  const picture = /^\/(brands|who)\//.test(u.pathname)
  e.respondWith(caches.match(e.request, { ignoreSearch: true }).then(r => r ?? fetch(e.request).then(n => { if (picture && n.ok) { const copy = n.clone(); e.waitUntil(caches.open(PICTURES).then(c => c.put(e.request, copy))) } return n })))
})
