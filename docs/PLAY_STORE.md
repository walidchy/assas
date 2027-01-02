# Google Play notes

Checked in December 2026. These rules change: read the linked pages again before publishing.

## Accessibility service
An app that uses the AccessibilityService API must declare it in the Play Console, explain the
use, and show the user a clear disclosure with consent before turning it on. The app already
shows that disclosure as the last onboarding step. The listing must say the same thing as the
app: it reads the name of the app being opened, nothing else.
Policy: https://support.google.com/googleplay/android-developer/answer/10964491

## New personal developer accounts
A personal account created after November 2023 must run a closed test with at least 12 testers
for 14 days in a row before it can ask for production access.
https://support.google.com/googleplay/android-developer/answer/14151465

## Selling from Morocco
Morocco is not in Google's list of countries where a developer can register as a merchant, so a
developer based there can publish free apps but cannot sell apps or in-app purchases through
Play. Buyers in Morocco are also limited: Google's payment page for Morocco lists carrier
billing with Maroc Telecom and says prepaid numbers may not be supported.
https://support.google.com/googleplay/android-developer/answer/9306917

Consequence for Assas: the app on Play stays free, and any payment happens on the website.
Check Play's payments policy before linking from the app to a payment page.

## Families policy
Assas is a tool for parents. Set the target audience to adults, not children, and say so in the
listing; otherwise the Families policy requirements apply.

## Installing from a file in 2027
Google is rolling out developer verification: since 30 September 2026 in Brazil, Indonesia, Singapore
and Thailand, and for all certified Android phones in 2027. After that, an APK from a developer who is
not registered installs only through adb or an "advanced flow". Students can ask for a free account
that shares an app with up to 20 devices, which is enough for the first testers.
https://developer.android.com/developer-verification
