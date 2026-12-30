# Architecture

```
assas/
├─ android/
│  ├─ core/   pure Kotlin: rules, quiz, questions, PIN, state      (unit tests)
│  └─ app/    Compose UI, accessibility service, DataStore          (screen tests)
├─ content/assets/questions/   p1.json … c3.json, packaged into the APK as assets
├─ web/
│  ├─ public/   index.html (landing + signup), game/ (قنع العساس), privacy.html
│  ├─ api/      guard.js, signup.js, stats.js   (Vercel functions)
│  └─ lib/      guard.js, doors.js, store.js, phone.js, http.js
└─ docs/
```

## Android: how the lock works

1. `GuardAccessibilityService` receives `typeWindowStateChanged` and gets the package name of
   the app that came to the front. It reads nothing else.
2. It asks `Gate.decide(state, package, now)` in `core`:
   - `ALLOW`: not a locked app, or an unlock is still running.
   - `ASK_QUESTIONS`: locked app, no unlock running.
   - `DAILY_CAP_REACHED`: the day's minutes are used up.
   - `REQUIRE_PIN`: Settings, the installer or Assas itself (`ProtectedPackages`), unless a
     parent entered the PIN in the last 5 minutes.
3. For anything but `ALLOW` it starts `GuardActivity` on top (own task, not in recents).
4. `GuardViewModel` runs a `Quiz` (core state machine). Questions come from `MathGenerator`
   (generated per grade) and `QuestionBank` (the JSON files), mixed by `QuestionPicker`.
5. When the quiz is passed, `AssasState.grantUnlock` records the unlock and the minutes, and the
   activity closes. When the unlock ends, the next window event brings the guard back.

## State

One serializable `AssasState` (rules, locked packages, grade, PIN hash and lockout, unlock,
day log, recent mistakes), stored as JSON by a typed `DataStore`. Every change is a pure
function on the state in `core` (`onDay`, `recordAnswer`, `grantUnlock`, `tryPin`), which is why
it can be tested without a phone. Backup is off: the state holds the PIN hash.

PIN: PBKDF2 with a random salt. Five free tries, then a wait that doubles from 30 s to 15 min.

## UI

`MainActivity` shows onboarding (language, PIN, grade, apps, accessibility disclosure) until it
is done, then the parent area behind `PinGate`: home, apps, rules, report. It locks again when
the activity stops. Dependencies are wired by hand in `AppContainer`; there is no DI library.

`ScreensTest` renders every screen with Robolectric and Roborazzi into
`android/app/build/screens`, in Darija plus French and English samples.

## Web

Static files plus three functions, no framework and no dependencies.

- `POST /api/guard`: one line from the player, one answer from the guard. The player's text is
  passed to the model as a quoted JSON string. The model proposes a score; `readVerdict` clamps
  it and decides whether the door opens (`OPEN_FLOOR`). Two counters stand in front of the model:
  per visitor per hour and a global daily cap.
- `POST /api/signup`: normalizes the phone number, needs the consent box, stores number, grade,
  language and time in Upstash Redis. Refuses when the store is not durable.
- `GET /api/stats`: signup count and today's guard calls, behind `ASSAS_ADMIN_KEY`.

`lib/store.js` speaks the Upstash REST API and falls back to memory for tests and local work.

## Limits known today

- A child can still get around the lock: safe mode, another launcher, force-stopping the
  service on some phones. Device-owner mode would close most of these and is not built.
- Phone makers (Xiaomi, Oppo, Huawei) often kill accessibility services to save battery. Each
  needs its own "keep running" instruction; none is written yet.
- The lock is untested on a real device.
