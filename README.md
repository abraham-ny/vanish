# Vanish - anonymous temporary chats for Ubuntu Touch (Lomiri)

QML client. No accounts, text only, any number of people per chat,
every chat vanishes 24 h after creation unless a member keeps a read-only copy **on their own device**.

## 2. Run / build the client

```bash
pip3 install clickable-ut        # once
clickable desktop                # run on your computer
clickable                        # build + install + launch on a connected device
clickable build --arch arm64     # produce the .click (in build/…/app)
clickable review                 # lint before OpenStore upload
```

## 3. How it works
* **Identity.** Every chat gets a fresh random member UUID generated on the phone; the chosen display name is
  per chat (spaces/emoji fine, `@` removed). Names are made unique inside a chat (`Sam`, `Sam (2)`).
  Chats can't be linked to each other server-side; only the device id in `Users` is logged for statistics.
* **Colours.** The server gives each member a random hue far from those already used in that chat.
* **Read by.** Each member has a read pointer; a message is "read by" everyone whose pointer is >= its number.
  Tap *Read by N* to see who has / hasn't.
* **Keep.** Messages are cached locally while a chat is active. Tapping ★ Keep marks it; after expiry it stays as a
  read-only local copy. Not kept = removed locally when it expires.
* **Mute / pin / leave** are local (leave also tells the server so you stop appearing as a member).
* **Mentions.** `@name` of current members is highlighted; typing `@` offers a member picker.
* **Links** (`http(s)://…`, `www.…`) are underlined and coloured; tapping opens the browser.
* **Public tab.** Chats created with "List in Public chats" appear for everyone, sorted by member count.

## 4. Known limits
* **Notifications only while the app is open** (in-app banner + unread badges). A sheets-only backend has no way to
  wake a closed app; real push would need a push server / UBports push token.
* Polling: 2.5 s for the open chat, 15 s for the rest, so
  this suits hundreds, not tens of thousands, of simultaneous users. Raise the intervals in `lib/Store.qml` if needed.
* Edit the links in `qml/js/config.js` (source repo, feedback site, donation links) - they are placeholders.

## 5. Release pipelines (GitLab and GitHub)

Both build `vanish.vitalsoft_amd64.click`, `_arm64.click` and `_armhf.click` with Clickable's
`clickable/ci-20.04-<arch>` Docker images and share `ci/prepare.sh` + `ci/build-click.sh`.

| | GitLab (`.gitlab-ci.yml`) | GitHub (`.github/workflows/release.yml`) |
|---|---|---|
| Every branch push | click job artifact (30 days) | click + APK workflow artifacts |
| Tag `vX.Y.Z` | uploads the click to the Package Registry + creates a Release | creates a Release with the click and the Android APK |
| Backend URL | CI/CD variable `VANISH_API_URL` (Protected; can't be Masked, the URL has `_` and `-`) | secret `VANISH_API_URL` |

Release steps: bump `version` in `manifest.json.in`, commit, then `git tag v0.2.0 && git push --tags`.
The pipeline fails if the tag and manifest version differ, or if `VANISH_API_URL` is missing on a tag.
The URL is injected into `qml/js/config.js` at build time so it never sits in the repo, but it is plain text
inside the finished `.click` (a click is a zip), so treat the URL as obscure, not secret.

The app is pure QML, so a single `all` click would also run everywhere (that is what a local `clickable build` now
produces). The three per-arch files exist because you asked for them; drop two matrix entries to publish just one.

## 6. Android app (`android/`)

QML and `Lomiri.Components` cannot run on Android, so the Android version is a native **Kotlin + Jetpack Compose**
app (Material 3, minSdk 24, targetSdk 35). It speaks the same Apps Script protocol as the click, so Android and
Ubuntu Touch users can share chats. Same features: create/join by code, per-chat names and colours, read-by,
@mentions, link highlighting, keep/mute/pin/leave, Public tab with "Joined", search with suggestions, themes,
hidden dev mode (tap **Dark** five times in Settings), no logging of the backend URL.
Android extras: system notifications (checked about every 15 min while the app is closed; Android's minimum
for periodic jobs), and nothing is included in Android backups.

```
android/app/src/main/java/com/vitalsoft/vanish/
  core/   pure Kotlin: link/@mention parsing, time + code formatting, list preview   (unit-tested)
  data/   Db (SQLite, same schema as the QML app), Api (GET ?p=), Repo (state + sync loop, port of Store.qml)
  ui/     Compose screens
```

Build on GitHub: the `apk` job in `.github/workflows/release.yml` runs the unit tests and `assembleRelease`.
Locally (JDK 17, Android SDK, Gradle 8.10+): `cd android && gradle :app:assembleRelease`
(optionally `-PVANISH_API_URL=...`; otherwise enter the URL via dev mode).

* Version = `manifest.json.in` version (one number for both apps); `versionCode = major*10000 + minor*100 + patch`.
* **Signing:** create a key once and keep it forever (updates must be signed with the same key):
  `keytool -genkeypair -v -keystore vanish.jks -alias vanish -keyalg RSA -keysize 2048 -validity 10000`
  then add repo secrets `ANDROID_KEYSTORE_BASE64` (`base64 -w0 vanish.jks`), `ANDROID_KEYSTORE_PASSWORD`,
  `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Without them the APK is signed with a debug key and still installs.
* The backend URL is compiled into the APK in plain text, like in the click: obscure, not secret.
