import { createHash } from 'node:crypto'
import { readFileSync } from 'node:fs'
import react from '@vitejs/plugin-react'
import { defineConfig, type Plugin } from 'vite'

/** The service worker, with the names of this build's files in it, so the app opens without internet. */
const offline = (): Plugin => ({
  name: 'offline', apply: 'build', enforce: 'post',
  generateBundle(_, bundle) {
    const files = ['/', ...Object.keys(bundle).filter(f => f !== 'index.html').map(f => `/${f}`), '/figtree.ttf', '/icon.svg', '/icon-192.png', '/manifest.webmanifest', '/who/penny.webp']
    const code = readFileSync('src/sw.js', 'utf8'), v = createHash('sha256').update(code + files.join() + Object.values(bundle).map(b => b.type === 'chunk' ? b.code : String(b.source)).join()).digest('hex').slice(0, 10)
    this.emitFile({ type: 'asset', fileName: 'sw.js', source: code.replace('__FILES__', JSON.stringify(files)).replace('__V__', v) })
  },
})
export default defineConfig({ plugins: [react(), offline()], define: { __VERSION__: JSON.stringify(JSON.parse(readFileSync('package.json', 'utf8')).version) }, build: { target: 'es2022', chunkSizeWarningLimit: 900 } })
