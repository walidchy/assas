# Architecture

```
assas/
├─ android/
│  ├─ core/   pure Kotlin: rules, quiz, questions, PIN, state      (unit tests)
│  └─ app/    Compose UI, accessibility service, DataStore          (screen tests)
├─ content/assets/questions/   p1.json … c3.json, packaged into the APK as assets
├─ web/
│  ├─ public/   index.html (landing + signup), try/ (the guard on a phone), game/ (قنع العساس), privacy.html
│  ├─ api/      guard.js, signup.js, stats.js   (Vercel functions)
│  ├─ lib/      guard.js, doors.js, store.js, phone.js, http.js
│  └─ tools/    questions.mjs (bank → try/questions.json), share-links.mjs (run by Vercel)
└─ docs/
```

## Android: how the lock works

1. `GuardAccessibilityService` receives `typeWindowStateChanged` and gets the package name of
   the app that came to the front. It reads nothing else.
2. It asks `Gate.decide` in `core`, which knows the state, the package and the time:
   - `ALLOW`: not a locked app, or minutes are still running.
   - `ASK_QUESTIONS`: locked app, no minutes running.
   - `DAILY_CAP_REACHED`: the day's minutes are used up.
   - `BEDTIME`: locked app between the two hours the parent chose.
   - `REQUIRE_PIN`: Settings, the Play Store, the installer, the makers' battery managers or Assas
     itself (`ProtectedPackages`), unless a parent entered the PIN in the last 5 minutes.
3. For anything but `ALLOW` it starts `GuardActivity` on top (own task, not in recents).
4. `GuardViewModel` runs a `Quiz` (core state machine). Questions come from `MathGenerator` and
   `ConjugationGenerator` (made per grade) and `QuestionBank` (the JSON files), mixed by
   `QuestionPicker`.
5. When the quiz is passed, `AssasState.grantUnlock` records the unlock and the minutes, and the
   activity closes.
6. Nothing happens on the screen when minutes end or bedtime starts, so no event comes.
   `Gate.msUntilChange` says when the answer will next be different and the service looks again
   at that moment (`lookAgain`), at every change of the state, and when the screen wakes up.
7. The service only hears what opens while it runs. The system starts it some seconds after the
   phone, and again when it ended the process to save memory, and does not say what is in front.
   The guard then sends the phone to its home screen once (`Gate.startsFromHome`), and everything
   that opens from there is heard.
8. `InstalledApps.neverLocked` names the phone app and the home screen of this phone. The gate lets
   them through even when they are on the list.

Two things the emulators taught: a video app told to leave floats its picture beside the guard,
so the guard is started without the "user is leaving" hint; and from Android 11 an app does not
see the home screen unless the manifest asks (`<queries>`), and the guard stood in front of it.

## State

One serializable `AssasState` (rules, locked packages, grade, PIN hash and lockout, unlock,
day log, recent mistakes), stored as JSON by a typed `DataStore`. Every change is a pure
function on the state in `core` (`onDay`, `recordAnswer`, `grantUnlock`, `tryPin`), which is why
it can be tested without a phone. Backup is off: the state holds the PIN hash.

PIN: PBKDF2 with a random salt. Five free tries, then a wait that doubles from 30 s to 15 min.
The rescue code (eight digits, shown once) is stored the same way and shares the wait. It opens
nothing by itself: it lets the parent choose a new PIN.

What a code opened closes again when its screen leaves (`GuardActivity.onStop`, `MainActivity`), and
an answer that comes after the parent left is dropped. Keep that in any new screen behind a code.

## UI

`MainActivity` shows onboarding (language, PIN, rescue code, grade, apps, accessibility disclosure) until it
is done, then the parent area behind `PinGate`: home, apps, rules, report. It locks again when
the activity stops. Dependencies are wired by hand in `AppContainer`; there is no DI library.

`ScreensTest` renders every screen with Robolectric and Roborazzi into
`android/app/build/screens`, in Darija plus French and English samples. `LockOnDeviceTest` plays
a child on an emulator with a small fake game, and `scripts/check-after-reboot.sh` restarts the
phone, kills the process and installs an app behind the guard's back.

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

- A child can still get around the lock: safe mode does not start the service. Device-owner mode
  would close this and is not built.
- Phone makers (Xiaomi, Oppo, Huawei) often kill accessibility services to save battery. The
  parents' area lists the steps for the maker of the phone (`PhoneMaker`); they are written from
  the makers' menus and not tried on their phones.
- A video that already floats when the minutes end keeps playing in its corner: the service sees
  names of apps, not windows.
- The lock has run on emulators only, never on a real phone.
