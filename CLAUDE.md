# Assas: notes for Claude Code

Read `docs/ARCHITECTURE.md` first. `docs/ROADMAP.md` says what comes next.

## Commands

```bash
cd android && ./gradlew :core:test                 # pure logic, fast
cd android && ./gradlew :app:testDebugUnitTest     # renders every screen to app/build/screens/*.png
cd android && ./gradlew :app:lintDebug :app:assembleDebug
cd web && npm test
cd web && ASSAS_FAKE_GUARD=1 npm run dev           # local site without an API key
```

After any UI change, run the screen tests and look at the PNGs. That is the only way to see the
app without a device.

## Rules of the codebase

- **Logic goes in `android/core`**, with a unit test. `core` must not import Android. The app
  module only draws state and forwards events.
- **State is one object**, `AssasState`, changed only through its reducer functions and saved by
  `StateStore`. No second source of truth.
- **The accessibility service reads one thing**: the package name of the window that opened
  (`typeWindowStateChanged`). Never add `canRetrieveWindowContent`, never read screen text. The
  Play Store disclosure and the privacy page both promise this.
- **The app has no INTERNET permission.** Adding it changes the privacy promise; do not add it
  without the owner deciding so.
- **Strings**: every user-facing string exists in `values/` (English), `values-fr/` and
  `values-ar/` (Darija). Darija uses locale `ar-MA` so digits stay Western. Maths prompts are
  forced left-to-right; a French or English fragment inside a Darija sentence goes through `isolate()`.
- **Colours** come from `ui/Theme.kt`. No default Material purple anywhere.
- **Question bank** (`content/assets/questions/<grade>.json`): the right answer is the first
  choice in the file; the app shuffles. `QuizAndBankTest` validates every file.
- **Web**: no dependencies, no build step. Scripts stay in separate files (the CSP forbids inline
  scripts). Each API route exports `createHandler` for tests. `web/lib/doors.js` and the `DOORS`
  list in `web/public/game/game.js` must stay in the same order with the same start/max values.
- Money is spent by `/api/guard` only. Keep both rate limits in front of the model call.

## Commits

Commit as the repository owner only (Walid Chyboub). No Claude author, no `Co-Authored-By`
line, no "Generated with" footer.
