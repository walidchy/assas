# العساس · Assas

A robot guard for a child's phone. The parent picks the apps to lock; when the child opens one,
the guard asks questions from the child's school grade and opens the app for a few minutes only
after correct answers. Darija first, with French and English. Everything stays on the phone.

| At the door | A question | The door opens | Bedtime | Parents | Report |
|---|---|---|---|---|---|
| ![](docs/screens/guard-1-intro.png) | ![](docs/screens/guard-2-maths.png) | ![](docs/screens/guard-6-passed.png) | ![](docs/screens/guard-9-night.png) | ![](docs/screens/parent-3-home.png) | ![](docs/screens/parent-5-report.png) |

## What the guard does

- Stops a locked app, asks as many questions as the parent chose, then counts the minutes and
  comes back by himself when they are over. A wrong answer costs a few seconds, more for each
  one in a row, so that guessing is slower than reading.
- Sleeps with the child: at bedtime the locked apps stay closed, with no questions asked.
- Keeps a daily limit, and lets a parent give more minutes at the door with the code.
- Locks an app that was installed while nobody looked, until the parent decides.
- Asks for the code before the phone's Settings, the Play Store, the installer and the
  battery managers of the phone makers, the places where he could be switched off. A rescue code,
  shown once at the setup, lets in a parent who forgot the code.
- Never stands in front of the phone app or the home screen: a child can always call and pick up.
- Shows the parent the minutes of the last seven days and the questions to go over again.

Want to see it first? `web/public/try` is the guard on a phone in the browser, with the real
questions and minutes that run fast.

## What is in the repo

| Folder | What | Stack |
|---|---|---|
| `android/core` | The rules: gate, quiz, maths and conjugation generators, question bank, PIN, state. No Android. | Kotlin/JVM |
| `android/app` | The app: guard screen, accessibility service, onboarding, parent screens. | Kotlin, Compose, DataStore |
| `content/` | The question bank, one JSON file per grade (P1 to C3). | JSON |
| `web/` | Landing page with signup, the trial phone, the game "قنع العساس", three API routes. | Static HTML/JS, Vercel functions, no dependencies |
| `docs/` | Architecture, roadmap, Play Store notes. | |

## Run it

```bash
# Android (JDK 17, Android SDK 36)
cd android
./gradlew :core:test :app:testDebugUnitTest   # logic tests + a PNG of every screen in app/build/screens
./gradlew :app:assembleDebug                  # app/build/outputs/apk/debug/app-debug.apk
./scripts/try-the-lock.sh                     # the lock itself, on a running emulator or a phone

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

Working and checked by tests on every push: the rules, every screen (rendered in tests), the web
API and pages, and the lock itself on emulators with Android 10, 14 and 16: a locked app, the end
of the minutes, sleep and wake, a restart of the phone, a floating video, a new app, the first
setup, a forgotten code.

Not done yet:

- The app has **never run on a real phone**. Xiaomi, Oppo, Huawei and others close services to
  save battery, and no emulator shows that. The app lists the steps for each maker, written from
  their menus and not yet tried on them.
- The 181 hand-written questions have not been reviewed by a teacher.
- The game has not been played against the real model from this code, only against a canned guard.
- No payment, no Play Store listing. See `docs/ROADMAP.md` and `docs/PLAY_STORE.md`.
- No license chosen: until one is added, all rights are reserved.
