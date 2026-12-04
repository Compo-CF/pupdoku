# Pupdoku: Google Play, what only Anthony can click (2026-12-04)

Package **`com.compofelice.pupdoku`** (permanent once published). Latest signed AAB: GitHub release
`android-build-N` on Compo-CF/pupdoku (newest = highest N), file `pupdoku-1.0.0-<versionCode>.aab`
(versionCode = 100 + run number). Every push to `android/**` on master builds one, runs the iOS-vs-Android
puzzle parity diff and an emulator smoke test. Everything after A4 runs from CI (no local gcloud login).

## A. Create the app + first upload (about 20 min, Console only: there is no API for these)
1. play.google.com/console > **Create app**: name `Pupdoku: Puppy Puzzles`, language English (US),
   **Game**, **Free**, tick the two declarations > Create app.
2. **Users and permissions** > Invite new users > `play-publisher@restaurantsfeed.iam.gserviceaccount.com`
   > App permissions > add Pupdoku > tick **View app information**, **Release apps to testing tracks**,
   **Manage testing tracks and edit tester lists**, **Manage store presence** (listing + products),
   **Release to production** > Invite. (Missing the testing permissions = 403 at commit.)
3. **Test and release > Testing > Internal testing** > Create new release > accept Play App Signing
   (Google-generated key) > upload the newest `.aab` from https://github.com/Compo-CF/pupdoku/releases
   > release name auto > Next > **Save and publish**. The first release on any track can't be done by API,
   and products can't be created until a build with the billing permission has been rolled out.
   Testers tab: add your own Gmail, open the opt-in link on your phone, install.
4. Let the CI publisher upload Pupdoku builds (one-time, 1 minute, in a terminal):
   ```
   gcloud auth login
   gcloud iam service-accounts add-iam-policy-binding play-publisher@restaurantsfeed.iam.gserviceaccount.com --project=restaurantsfeed --role=roles/iam.workloadIdentityUser --member="principalSet://iam.googleapis.com/projects/896206213654/locations/global/workloadIdentityPools/github/attribute.repository/Compo-CF/pupdoku"
   ```
   (Claude's gcloud login has expired and needs your browser sign-in.)
5. Message the Pupdoku session "Play app exists". Claude then pushes listing, products and later builds (C).

## B. App content (Policy and programs > App content). Answers read from the Android code
1. **Privacy policy:** `https://afterhoursdevstudio.com/pupdoku/privacy/`
2. **App access:** All functionality is available without special access (no login, no account).
3. **Ads:** Yes (AdMob: banner on the home screen only, interstitial between puzzles after 5 wins at most
   every 3 wins / 3 minutes, optional rewarded hint). Never on the board.
4. **Content rating (IARC):** email `hello@afterhoursdevstudio.com`, category **Game** (puzzle).
   Violence, blood, fear, sexuality, language, drugs, gambling, crude humour: **No** to all.
   User interaction / chat / UGC: **No**. Shares location: **No**. Digital purchases: **Yes**.
   Loot boxes: **No** (every purchase gives a stated item). Expected: Everyone / PEGI 3.
5. **Target audience:** your call. Recommended **13-15, 16-17, 18+** (as Ghostline/Neatly). Choosing an
   under-13 range brings in the Families policy (Families-certified ad SDK settings, teacher-approved
   rules); the code sends a G max ad rating but is not set up for Families. "Could the store listing
   unintentionally appeal to children?" Puppies may make Google ask; answering **Yes** there triggers an
   extra review but no code change while the target stays 13+. Tell Claude if you want an under-13 band.
6. **Data safety:** collects data: **Yes** (Google Mobile Ads SDK only; the app has no server, no account,
   no analytics SDK). Encrypted in transit: **Yes**. Deletion request: **No** (we store nothing; progress
   stays on the device and in the user's own Android backup). Ads consent can be declined (UMP form).

   | Data type | Collected | Shared | Purpose |
   |---|---|---|---|
   | Location > **Approximate location** (IP-derived, by AdMob) | Yes | Yes | Advertising, Analytics, Fraud prevention |
   | App activity > **App interactions** | Yes | No | Analytics, Advertising |
   | App info and performance > **Crash logs**, **Diagnostics** | Yes | No | Analytics |
   | Device or other IDs > **Device or other IDs** (advertising ID, app set ID) | Yes | Yes | Advertising, Analytics, Fraud prevention |

   Not collected: personal info, financial info (Google Play takes payments), health, messages,
   photos/videos, audio, files, calendar, contacts, web history, precise location.
7. **Advertising ID:** **Yes**, Advertising or marketing + Analytics. The AAB declares
   `com.google.android.gms.permission.AD_ID` (from the AdMob SDK), so "No" would contradict the manifest.
8. Government apps **No** · Financial features **none** · Health **none** · News **No**.
9. **Store settings** (Grow users > Store presence > Store settings): category **Game > Puzzle**,
   tags Puzzle, Logic, Brain games. Email `hello@afterhoursdevstudio.com`. Website
   **`https://apps.compofelice.com/`** exactly (AdMob reads app-ads.txt there; `listing.py` also sets it).

## C. Claude does these once A is done (CI, keyless)
- `gh workflow run play-setup.yml -R Compo-CF/pupdoku -f step=listing`: title, short + full description
  (`store/play/listing_en-US.json`), icon, feature graphic, 6 phone screenshots, website.
- `gh workflow run play-setup.yml -R Compo-CF/pupdoku -f step=products`: 13 one-time products + the
  `paradepass_monthly` subscription (base plan `monthly`, $2.99), from `android/play/products.json`,
  USD prices converted per region by Google. Same prices and contents as iOS.

  | Play id | iOS id (com.centricfiber.pupdoku.) | Price | Type |
  |---|---|---|---|
  | `paradepass_monthly` / base plan `monthly` | paradepass.monthly | $2.99/mo | subscription |
  | `removeads` | removeads | $2.99 | one-time (acknowledged) |
  | `starterpack` | starterpack | $1.99 | one-time: 600 Bones + Remove Ads + Midnight |
  | `bones_80` / `bones_500` / `bones_1200` / `bones_2800` | bones.80 ... bones.2800 | $0.99 / 4.99 / 9.99 / 19.99 | consumable |
  | `hints_small` / `hints_large` | hints_small / hints_large | $0.99 (10) / $2.99 (50) | consumable |
  | `eventpass_spooky2026` / `eventpass_winter2026` | eventpass.spooky2026 / winter2026 | $2.99 | one-time |
  | `tip_small` / `tip_medium` / `tip_large` | tip.small / medium / large | $0.99 / 2.99 / 4.99 | consumable |

- Every later build: `gh workflow run android.yml -R Compo-CF/pupdoku -f play_track=internal`
  (or `alpha` for the closed test once that track has had its first release, by hand like A3).

## D. Android AdMob (5 min, AdMob Console)
apps.admob.com > Apps > Add app > **Android**, "Is the app listed on a supported app store?" **No** (until
production) > name `Pupdoku Android` > Add. Then Ad units: **Banner** `PD Android Banner` (adaptive),
**Interstitial** `PD Android Interstitial`, **Rewarded** `PD Android Rewarded` (defaults). Send Claude the
App ID (`ca-app-pub-1927040492403163~...`) and the 3 unit IDs (`/...`). Claude puts them in
`android/gradle.properties` (`pupdoku.admob*`), rebuilds, uploads to internal. Also: Privacy & messaging >
the EU (GDPR) message > add **Pupdoku Android** > Publish. Until then release builds use Google's test
units (no revenue, no risk). After production: link the AdMob app to the Play listing.

## E. Closed test, the gate to production (personal account: >= 12 opted-in testers, 14 straight days)
1. Testing > **Closed testing** > use Alpha > Testers: **Email list** named `Pupdoku testers`
   (a dedicated list per app; not a Google Group) > add 15+ addresses.
2. Create the first closed release **by hand** ("Add from library", same AAB as internal) > Send for
   review. Opt-in link: `https://play.google.com/apps/testing/com.compofelice.pupdoku`.
3. Testers: real people, plus optionally a paid service (PrimeTestLab supplied 103 testers for Loop & Bloom
   as a CSV). **Paid = your call on the amount; nothing is bought without your OK.** Disclose it in the
   production application.
4. Day 14+ with >= 12 opted in: Dashboard > **Apply for production access**; after approval do the FIRST
   production release in the Console (no API for a track's first release; set Countries/regions first).

## Notes
- Upload keystore: `~/android-upload-keys/pupdoku-upload.jks` (alias `upload`, password in
  `pupdoku-upload.txt` next to it), also in repo secrets `ANDROID_KEYSTORE_*`. Never committed. Upload-key
  SHA-256 `C5:69:77:76:70:2B:66:44:0C:FB:CC:5A:F6:1F:9E:31:A1:B3:FC:62:0A:CE:7C:8D:73:84:71:7A:10:D0:06:09`.
- Listing screenshots are the iOS 4.0 shots padded to 2:1. Android captures come from the CI smoke test
  (`smoke-*.png` on each release) if you prefer them.
