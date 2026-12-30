# Leftover on the web, and the sync server

The installable web app at [leftover.harshaltiwari.xyz](https://leftover.harshaltiwari.xyz), and the small server that keeps devices the same. The Android app uses the same server.

- `src/core/` money rules, storage, encryption and sync, with no user interface. `ledger.ts` follows the Android app's `domain/Ledger.kt`: change both together.
- `src/ui/` the pages (React).
- `worker/` the server: a Cloudflare Worker with one Durable Object per account. It stores only records that were encrypted on a device.

```bash
npm ci
npm run dev          # the app and a local server on http://localhost:8799
npm test             # money rules, encryption and sync
SERVER=http://localhost:8799 npm test             # and the server itself, while `npm run dev` runs
SERVER=http://localhost:8799 PAIR=1 npm test      # and the Android app on the same account (needs the Android SDK)
SERVER=http://localhost:8799 npm run test:chrome  # every page, in Chrome, as three devices
node test/panels.mjs                              # every panel and welcome step, at five sizes, light and dark
node test/desktop.mjs                             # does everything line up on a computer?
npm run deploy       # needs a Cloudflare account; the address is set in the Worker's Domains page
```

## How sync works

Your password makes two keys on the device (PBKDF2-SHA256, 600,000 rounds). One proves to the server that it's you. The other locks a random data key, and that key encrypts every record (AES-256-GCM). The server gets the first key and the locked records, never the password or the data key. The recovery code does the same job as the password.

Each record carries the time it was edited. The later edit wins, and a tie goes to the copy already on the server. Changing the scheme means changing `src/core/crypto.ts` and Android's `sync/SyncCrypto.kt` together: a test on each side checks the same values.
