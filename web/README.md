# Royalemate Web

Responsive, mobile-first web version of **Royalemate** (*"Think Strategically. Rule Royally."*) built with React, TypeScript, and Vite. Works directly in Google Chrome on Android and desktop browsers—no APK, AAB, Android Studio, or Play Console required.

## Included Features
- Complete Royalemate v2.0 rules engine (8×8 board, King + 3 Pawns setup, Liquidity 5→10 with +1 to both players, piece purchasing onto rank 1, active piece limits, max 4 Queens promotion cap, check/checkmate, anti-cheat sequence guard, shared 15:00 timer with material-value endgame scoring)
- 4 strategic Royal AI levels (`Beginner`, `Intermediate`, `Advanced`, `Expert`)
- Local Duel (`Pass & Play` with optional auto-flip)
- Real-time Online PvP, Ranked Arena, Private Rooms (6-char code), Leaderboards, and Tournaments via optional Firebase Web config
- 3 board themes (`Royal Midnight`, `Classic Walnut`, `Emerald Court`), sound effects (Web Audio), mobile vibration haptics, move & integrity audit log, profile, match history, and installable PWA manifest

## Run Locally
```bash
cd web
npm install
npm run dev
```

## Run Rules Tests & Build
```bash
cd web
npm test
npm run build
```

## Deploy to a Public URL
- **Vercel**: Import this repository with Root Directory set to `web` (`npm run build` → `dist`).
- **Netlify**: Import with Base Directory set to `web` (`netlify.toml` included).
- **Firebase Hosting**: Run `npm run build` inside `web`, then `firebase deploy --only hosting`.

To enable live Google Sign-In and online multiplayer on the website, copy `.env.example` to `.env` (or add the same variables in Vercel/Netlify) and fill in your Firebase web app keys (`VITE_FIREBASE_*`).
