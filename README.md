# العساس · Assas

A robot guard for a child's phone. The parent picks the apps to lock; when the child opens one,
the guard asks questions from the child's school grade and opens the app for a few minutes only
after correct answers. Darija first, with French and English. Everything stays on the phone.

| Guard asks | Right answer | Parent home | Report |
|---|---|---|---|
| ![](docs/screens/guard-2-maths.png) | ![](docs/screens/guard-5-right.png) | ![](docs/screens/parent-3-home.png) | ![](docs/screens/parent-5-report.png) |

## What is in the repo

| Folder | What | Stack |
|---|---|---|
| `android/core` | The rules: gate, quiz, maths generator, question bank, PIN, state. No Android. | Kotlin/JVM |
| `android/app` | The app: guard screen, accessibility service, onboarding, parent screens. | Kotlin, Compose, DataStore |
| `content/` | The question bank, one JSON file per grade (P1 to C3). | JSON |
| `web/` | Landing page with signup, the game "قنع العساس", three API routes. | Static HTML/JS, Vercel functions, no dependencies |
| `docs/` | Architecture, roadmap, Play Store notes. | |

## Run it

```bash
# Android (JDK 17, Android SDK 36)
cd android
./gradlew :core:test :app:testDebugUnitTest   # logic tests + a PNG of every screen in app/build/screens
./gradlew :app:assembleDebug                  # app/build/outputs/apk/debug/app-debug.apk

# Web (Node 20+)
cd web
npm test
ASSAS_FAKE_GUARD=1 npm run dev                # http://localhost:3000, canned guard, no API key needed
```

Deploying the web side: import the repo in Vercel with **Root Directory = `web`**, then set the
variables listed in `web/.env.example` (`ANTHROPIC_API_KEY`, the Upstash Redis integration,
`ASSAS_ADMIN_KEY`). Without the key the game answers "not configured"; without Redis the signup
form refuses to take numbers rather than lose them.

## Status

Working and checked by tests: the rules, every screen (rendered in tests), the debug and release
builds, the web API, both web pages in a browser with a canned guard.

Not done yet:

- The app has **never run on a real phone**. The lock itself (the accessibility service) is the
  first thing to test on a device.
- The 91 hand-written questions have not been reviewed by a teacher.
- The game has not been played against the real model from this code, only against a canned guard.
- No payment, no Play Store listing. See `docs/ROADMAP.md` and `docs/PLAY_STORE.md`.
- No license chosen: until one is added, all rights are reserved.
