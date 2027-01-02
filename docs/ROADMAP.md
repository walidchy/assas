# Roadmap

The order matters: find out whether parents want this before building more.

## 1. Test on a real phone (first)
The emulators check the lock on every push, so this is about what they cannot show.
- Get the APK: GitHub, Actions, the last green run on `main`, `assas-debug-apk`.
- From Android 13 the accessibility switch is grey for an app installed from a file. On the app's
  own page in the settings: ⋮, then "Allow restricted settings". The setup explains it too.
- Install it on one Xiaomi, Oppo or Huawei phone and follow the maker's steps in the parents' area.
  Is the guard still there after a night?
- Try to remove it from the home screen with a long press. Some makers' home screens may uninstall
  without the system's own question, and then the code is never asked. If one does, a device
  administrator would stop it, at the price of a harder review on Google Play.
- Hand the phone to a child for an afternoon and watch: split screen, notifications, safe mode.
- Correct the package names and the steps of that maker (`ProtectedPackages`, `PhoneMaker`).

## 2. Find out whether parents want it
- Deploy `web/` on Vercel, set the variables in `web/.env.example`.
- Record the short video, run it with a small ad budget, send people to the landing page.
- Read the count at `/api/stats`. Working target, a guess and not a measured threshold:
  about 50 parents leaving a number in two weeks.

## 3. Only if step 2 works
- Have a teacher review the question bank; grow it per grade and per subject.
- Closed test on Google Play (see `PLAY_STORE.md`).
- Payment on the website, not in the app (see `PLAY_STORE.md`). The provider is not chosen.
- Harder lock: device-owner setup.
- Several children on one phone, a weekly summary for the parent.

## Decisions waiting for the owner
- License for the repository.
- Price and what stays free.
- Who answers deletion requests for phone numbers, and the CNDP declaration (below).

## Law: phone numbers
Parents' phone numbers are personal data under Moroccan law 09-08, overseen by the CNDP. Before
running ads that collect numbers, check with the CNDP whether this collection must be declared.
This file is not legal advice.
