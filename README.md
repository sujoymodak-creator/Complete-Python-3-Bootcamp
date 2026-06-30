# BongTrendz Android App

A native Android shell (Kotlin) around [bongtrendz.in](https://bongtrendz.in), the Shopify (Dawn theme)
storefront. WebView-based for speed, with native chrome (splash, pull-to-refresh, offline screen,
UPI/WhatsApp handoff) plus broadcast and order-status push notifications.

- Android app: `app/`
- Push backend (Firebase Cloud Functions): `functions/`

See the approved plan this was built from: ask Claude, or check `joyful-coalescing-puddle.md` in
the Claude Code plans folder if you still have it.

## Current status

The app **builds and runs today** with a WebView shell, pull-to-refresh, offline handling, and
external-link/UPI/WhatsApp handoff — no further setup required for that part. Two things are
still placeholders until you provide them:

1. **App icon / splash** — currently a generated placeholder "B" mark. See "Swapping in the real logo" below.
2. **Push notifications** — the code is in place but inactive until you create a Firebase project
   and add `google-services.json` (see "Setting up Firebase" below). Without it the app just runs
   without push, nothing breaks.

## Prerequisites

- **Android Studio** (Koala/2024.1 or newer) — bundles the JDK and Gradle, simplest way to build.
- For the backend: **Node.js 20+** and the **Firebase CLI** (`npm install -g firebase-tools`).

## Building the app

1. Open this folder in Android Studio. Let it sync (it'll fetch the Gradle wrapper automatically).
2. Run on an emulator or device via the Run button. minSdk is 31 (Android 12), so use a matching
   emulator image or device.

No command-line Gradle wrapper jar is checked in — Android Studio creates/manages it on first
sync. If you prefer the command line, run `gradle wrapper --gradle-version 8.9` once (using any
local Gradle install) to generate `gradlew`/`gradlew.bat`.

## Swapping in the real logo

Once you have a square logo (PNG/SVG, transparent background):

- Replace `app/src/main/res/drawable/ic_launcher_foreground.xml` and `ic_launcher_background.xml`
  (easiest: in Android Studio, right-click `res` → New → Image Asset → Adaptive Icon, point it at
  your PNG, it regenerates these for you).
- Replace `app/src/main/res/drawable/ic_splash.xml` (the launch splash icon).
- Update brand colors in `app/src/main/res/values/colors.xml` (`brand_primary`, `status_bar`, etc).

## Setting up Firebase (enables push notifications)

1. Create a project at [console.firebase.google.com](https://console.firebase.google.com) (free).
2. Add an Android app to it with package name **`in.bongtrendz.app`**.
3. Download the generated `google-services.json` and place it at `app/google-services.json`.
4. Rebuild — push code activates automatically (`BuildConfig.HAS_FIREBASE` flips to `true`).
5. In the Firebase console, go to **Build → Cloud Messaging**; no further config needed for
   broadcast pushes.
6. **Sending a broadcast/promo push**: Firebase console → Messaging → New campaign → Notification
   → target **Topic** `all_users` → send. Every install auto-subscribes to this topic. No backend required.

Cloud Functions (for automated order-status push, next section) require upgrading the Firebase
project to the **Blaze (pay-as-you-go) plan**. It still has a generous free monthly quota — for a
store this size you're very unlikely to be billed anything, but Google requires a card on file.

## Setting up automated order-status push notifications

This requires one small Shopify theme edit plus deploying the Cloud Functions backend.

### 1. Theme edit (Dawn `theme.liquid`)

In Shopify admin → Online Store → Themes → Edit code → `layout/theme.liquid`, add this just
before `</body>`:

```liquid
{% if customer %}
<script>
  if (window.AndroidBridge && typeof window.AndroidBridge.registerCustomer === 'function') {
    window.AndroidBridge.registerCustomer("{{ customer.id }}", "{{ customer.email }}");
  }
</script>
{% endif %}
```

This only runs inside the Android app (`window.AndroidBridge` doesn't exist in a normal mobile
browser) and tells the app which Shopify customer is logged in on this device.

### 2. Deploy the Cloud Functions backend

```bash
cd functions
npm install
firebase login
firebase use --add          # pick your Firebase project, alias it "default"
                             # (or edit .firebaserc directly)
firebase functions:secrets:set SHOPIFY_WEBHOOK_SECRET
                             # paste a random secret string you'll also put into the Shopify webhook
firebase deploy --only functions
```

After deploying, note the two function URLs Firebase prints, e.g.:

```
https://us-central1-<your-project-id>.cloudfunctions.net/registerDevice
https://us-central1-<your-project-id>.cloudfunctions.net/shopifyOrderWebhook
```

### 3. Point the app at the backend

In the project root, create (or edit) `local.properties` and add:

```properties
PUSH_BACKEND_URL=https://us-central1-<your-project-id>.cloudfunctions.net
```

Rebuild the app — `registerDevice` calls now go to your deployed function.

### 4. Add Shopify webhooks

In Shopify admin → Settings → Notifications → Webhooks → Create webhook, add two webhooks, both
pointing at the `shopifyOrderWebhook` URL above, format **JSON**:

- Event: **Order creation** (topic `orders/create`) → triggers "Order confirmed" push
- Event: **Order fulfillment** (topic `orders/fulfilled`) → triggers "Order shipped" push

Use the same secret string for the webhook's signing secret as you set in
`SHOPIFY_WEBHOOK_SECRET` above (Shopify webhooks created this way are signed per-webhook; if
your Shopify plan only exposes one shared secret, use that one consistently).

### 5. Test end-to-end

Place a real (or minimal-value) test order on the live store while logged in on a device running
the app, and confirm the "Order confirmed" push arrives, then mark it fulfilled in Shopify admin
and confirm "Order shipped" arrives.

## Building a signed release APK (for sideloading / testing before Play Store)

1. In Android Studio: **Build → Generate Signed Bundle / APK → APK**.
2. Create a new keystore the first time (**save it somewhere safe and back it up** — losing it
   means you can't publish updates to the same app listing later).
3. Choose **release** build variant, build.
4. Transfer the resulting APK to a device and install it (enable "Install unknown apps" for
   whichever app you transfer it with).

## Publishing to Google Play (when ready)

Not required to use the app, but needed for public distribution:

1. Create a Google Play Console account (one-time $25 USD fee, identity verification can take a
   few days — worth starting early).
2. Create an app listing, fill in the store listing, screenshots, privacy policy URL, and the
   Data Safety form (this app reads device push tokens and forwards them with the logged-in
   customer's ID/email to the Firebase backend — declare accordingly).
3. Upload the signed release build (Play Console will ask you to opt into Play App Signing,
   recommended).

## Project structure

```
app/                Android app (Kotlin)
  src/main/java/com/bongtrendz/android/
    MainActivity.kt              WebView host, edge-to-edge, back nav, file chooser, deep links
    BongTrendzWebViewClient.kt   URL routing: in-app vs Custom Tabs vs external app handoff
    WebAppInterface.kt           JS bridge (window.AndroidBridge) for customer/push registration
    PushBackendClient.kt         HTTP client calling the Cloud Functions backend
    BongTrendzMessagingService.kt FCM message handling -> notifications
    BongTrendzApp.kt             Notification channel + Firebase init (guarded)
functions/           Firebase Cloud Functions (push backend)
  index.js           registerDevice + shopifyOrderWebhook
firebase.json, .firebaserc, firestore.rules   Firebase project config
```

Note: the Android `applicationId` is `in.bongtrendz.app` (used for Play Store/manifest), but the
Kotlin source package is `com.bongtrendz.android` — `in` is a reserved keyword in Kotlin, so it
can't be used as a source package segment. This is a normal, supported split (AGP's `namespace`
vs `applicationId`) and doesn't affect the published app's identity.
