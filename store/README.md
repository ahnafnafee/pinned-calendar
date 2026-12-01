# Play Store assets — Pinned Calendar

Everything needed to publish **Pinned Calendar** on Google Play, version
controlled so the live listing is reviewed in git (pattern borrowed from the
`player2` repo's `store/` folder, trimmed to what a solo app actually needs).

```
store/
├── README.md                                this file — publish guide + field map
├── listings/<locale>.md                     localized title / short / full description
├── play-listing.md                          locale index + shared listing settings
├── release-notes.md                         "What's New" per version
├── privacy-policy.md                        required by Play — host it, paste the URL
├── play_icon_512.png                        512×512 app icon (from design/assets/icon-512.png)
├── play_feature_graphic_1024x500.png        feature graphic (dark + orange, matches the screenshots)
├── _generate_assets.py                      re-runnable: copies icon + screenshots from design/, builds feature graphic
├── _publish_listing.py                      validates/syncs listings and maintains Play assets/tracks
└── screenshots/
    └── screen_N_<feature>_1080x1920.png     Play-ready phone shots (from design/assets/screenshot-N.png)
```

Image assets live in **`design/assets/`** (the orange pin icon and the captioned
screenshots). `_generate_assets.py` copies them into `store/` with Play-ready names and
builds the feature graphic (the one asset not in the design folder).

---

## Pre-publish checklist

**Graphics — done ✅**
- [x] App icon — `play_icon_512.png` (512×512, the orange pin icon from `design/assets/`)
- [x] Feature graphic — `play_feature_graphic_1024x500.png` (1024×500, dark + orange)
- [x] Phone screenshots: **7** in `screenshots/` (1080×1920, exact 9:16, 24-bit). Play needs 2 to 8.

**Text — done ✅** → `listings/`, `play-listing.md`, `release-notes.md`

**You still need to do in Play Console**
- [ ] Create the app (Productivity, Free, not primarily for children)
- [ ] Host `privacy-policy.md` and paste its URL (see below)
- [ ] Fill **Data safety** (answers below) and **Content rating** (answers below)
- [ ] Upload a signed **`.aab`** to a release track (build step below)
- [ ] Set **App access** = all functionality available without special access
- [ ] Declarations: contains ads = **No**, in-app purchases = **Yes** (optional tips)

---

## Where each asset goes in Play Console

| Play Console location | Asset / file |
|---|---|
| Store presence → Main store listing → App name | `listings/<locale>.md` → `#` heading |
| … → Short description | `listings/<locale>.md` → Short description |
| … → Full description | `listings/<locale>.md` → Full description |
| … → App icon | `play_icon_512.png` |
| … → Feature graphic | `play_feature_graphic_1024x500.png` |
| … → Phone screenshots | `screenshots/screen_*.png` |
| Store settings → App category | Productivity |
| Store settings → Contact details | email / website from `play-listing.md` |
| Policy → App content → Privacy policy | `https://pinnedcalendar.ahnafnafee.dev/privacy/` |
| Release → … → release notes | Auto-attached from `distribution/whatsnew/<version>/` by the Release workflow (see `release-notes.md`) |

### Privacy policy URL (required)
Primary: the marketing site's hosted page — `https://pinnedcalendar.ahnafnafee.dev/privacy/`
(source: `web/src/pages/privacy.astro`). Deploy the `web/` site first (see `web/README.md`),
then paste that URL. Before the site is live, the GitHub copy at
`https://github.com/ahnafnafee/pinned-calendar/blob/main/store/privacy-policy.md` works as a
fallback. There's a matching Terms page at `/terms/`.

---

## Data safety form (answers)

The app has **no INTERNET permission**, so this is the easy path:

- Does your app collect or share any of the required user data types? → **No**
- Is all user data encrypted in transit? → N/A (no data leaves the device)
- Do you provide a way to request data deletion? → N/A (the developer collects nothing; users can clear local app storage, and uninstall deletes it unless they explicitly select the Android 10+ **Keep app data** option)
- Result: **"No data collected, no data shared."**

If Play asks about permissions, justify them as in `privacy-policy.md`: calendar
read is for on-device display only; nothing is transmitted.

## Content rating questionnaire (answers)

- Category: **Utility / Productivity / Communication** (Reference: a utility app)
- Violence, sexual content, profanity, controlled substances, gambling, user-generated content sharing, location sharing → **No** to all
- Expected result: **Everyone**

## App content declarations

| Declaration | Answer |
|---|---|
| Privacy policy | URL above |
| Ads | No |
| In-app purchases | Yes: optional consumable tips (`tip_small`, `tip_medium`, `tip_large`); no features locked |
| App access (login required?) | No — all features available to everyone |
| Content rating | Everyone (from questionnaire) |
| Target audience | 13+ (not designed for children) |
| News app | No |
| COVID-19 / health | No |
| Data safety | No data collected or shared |
| Government app | No |

---

## Build the upload artifact (signed `.aab`)

Play wants an **Android App Bundle**, not an APK.

**Automated (recommended) — the Release workflow.** GitHub → Actions → **Release**
→ Run workflow, enter a semver `version` (e.g. `1.4.1`). It validates the version
(valid semver, not an existing tag, and strictly higher than the latest release),
derives a monotonic `versionCode` (`MAJOR*10000 + MINOR*100 + PATCH`), builds the
signed **`.aab`** (Play) and **`.apk`** (sideload), and publishes a `v<version>`
GitHub release with both attached. Check **publish_to_play** at dispatch to also upload the
`.aab` to Play's internal track (with release notes) automatically; otherwise download the
`.aab` and upload it by hand.

Every release requires these repository secrets (Settings → Secrets and
variables → Actions): `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`,
`RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD`.

Automated Play upload additionally requires:

- An existing Play Console app with package name `dev.ahnafnafee.pinnedcalendar`.
  The first bundle must be uploaded manually so Play associates the package and
  signing identity with the app.
- The Google Play Android Developer API enabled for a Google Cloud project.
- A service account invited to Play Console with app-scoped **Release apps to
  testing tracks** permission. Grant only the permissions this workflow needs.
- The complete service-account JSON stored in the GitHub Actions secret
  `PLAY_SERVICE_ACCOUNT_JSON`; never commit the JSON key.
- Non-empty, plain-text, maximum-500-character release notes for all 15 locales under
  `distribution/whatsnew/<version>/`. The workflow rejects a partial locale set.
- A bundle targeting the currently required Android API level with 16 KB-aligned
  native libraries. The release workflow checks APK packaging alignment; Play
  performs the final bundle validation.

See [Google's Android Publisher setup guide](https://developers.google.com/android-publisher/getting_started)
and `.github/workflows/release.yml` for the exact automated checks.

**Manual fallback.** With `keystore.properties` at the repo root (gitignored —
see `app/build.gradle.kts`):

```bash
./gradlew :app:bundleRelease   # → app/build/outputs/bundle/release/app-release.aab
```

Recommended either way: enroll in **Play App Signing** (Play holds the app signing
key; you keep an upload key).

---

## Localized listing text

The app and Play listing share the same 15-language set. Edit the header-driven files in
`store/listings/`, then validate them locally without credentials:

```bash
python store/_publish_listing.py --validate
```

To publish, open GitHub → Actions → **Play listing** → Run workflow and select
`sync_listings`. The workflow validates the exact locale set and Play character limits,
then updates all localized listings in one Play edit. It can also sync the English phone
screenshots or promote an existing internal-track version in the same atomic operation.

Locale codes: `ar`, `bn-BD`, `de-DE`, `en-US`, `es-ES`, `fr-FR`, `hi-IN`, `id`,
`it-IT`, `ja-JP`, `ko-KR`, `pt-BR`, `tr-TR`, `vi`, and `zh-CN`.

---

## Screenshots

Captioned screenshots (1080×1920) on the app's light theme, built from real emulator
captures with sample data. In carousel order:

1. `screen_1_agenda`: "Your week, pinned." The pin in the notification shade
2. `screen_2_reminders`: "Mark it done. Or snooze it." A reminder with its actions
3. `screen_3_week`: "Plans and to-dos. One glance." The week overview
4. `screen_4_repeat`: "Set it once. It repeats." Recurring to-dos
5. `screen_5_layout`: "Pin it your way." The notification layout preview
6. `screen_6_appearance`: "Make it yours." Material You theming
7. `screen_7_privacy`: "Private by design." Offline, no sign-in, open source

### To change or add screenshots
1. Edit the boards in the Open Screenshot Generator project "Pinned Calendar Play screenshots"
   and export each one to `design/assets/screenshot-N.png`.
2. Adjust the `SHOTS` list (order and feature labels) in `_generate_assets.py` if needed.
3. Run `python store/_generate_assets.py`. It rewrites `screenshots/screen_N_*` and pads anything not already within 2:1.

---

## Regenerating all assets

```bash
python store/_generate_assets.py
```
Copies the icon and every screenshot in `SHOTS` (`design/assets/screenshot-N.png`)
into `store/`, and builds the dark/orange feature graphic. Requires Pillow (`pip install pillow`).

---

## Intentionally skipped (vs. the player2 reference)

player2 is a large team app; these remain out of scope for this solo open-source utility:
- **Tablet / other device screenshots** — optional for phone apps; add a `screenshots/tablet/` folder if you want the tablet slots filled.
- **ASO strategy / custom store pages / EAS config** — not relevant here (this is a native Gradle app, not Expo).
