# AGENTS.md - Heartbeat Music Android

Read this first when working in `/Volumes/htdocs/CarrotMusicApp`.

## Scope

This is the native Android app for CarrotMusic / Heart Beat Play. Keep changes inside this project unless the task explicitly involves the source API at `/Volumes/htdocs/CarrotMusic/api.php`.

Do not scan generated or large directories:

- `.git/`
- `.gradle/`
- `app/build/`
- `build/`

Use `rg` or `find` with targeted paths before opening files.

## Project Map

- `settings.gradle`, `build.gradle`, `gradle.properties`: Gradle project config.
- `app/build.gradle`: Android app config, product flavors, dependencies, signing.
- `app/src/main/AndroidManifest.xml`: shared Android permissions, activity, media playback service.
- `app/src/mobile/AndroidManifest.xml`: mobile launcher.
- `app/src/tv/AndroidManifest.xml`: Android TV / Leanback launcher.
- `app/src/main/java/com/carrot/heartbeatmusic/MainActivity.java`: native UI, list/detail screens, language selector, player controls.
- `app/src/main/java/com/carrot/heartbeatmusic/MusicRepository.java`: API calls and local cache logic.
- `app/src/main/java/com/carrot/heartbeatmusic/Song.java`: song JSON model.
- `app/src/main/java/com/carrot/heartbeatmusic/MusicLanguage.java`: language/country JSON model.
- `app/src/main/java/com/carrot/heartbeatmusic/MenuListItem.java`: generic right-menu list item model.
- `app/src/main/java/com/carrot/heartbeatmusic/Artist.java`: artist detail JSON model.
- `app/src/main/java/com/carrot/heartbeatmusic/CloudPlaylist.java`: cloud playlist JSON model loaded after account login.
- `app/src/main/java/com/carrot/heartbeatmusic/MusicMenuAction.java`: interface for a right-panel menu action.
- `app/src/main/java/com/carrot/heartbeatmusic/ProfileMenuAction.java`: handles account login/profile and cloud playlist panel.
- `app/src/main/java/com/carrot/heartbeatmusic/MusicListMenuAction.java`: handles `Danh sách nhạc`.
- `app/src/main/java/com/carrot/heartbeatmusic/ArtistMenuAction.java`: handles `Nghệ sĩ`.
- `app/src/main/java/com/carrot/heartbeatmusic/GenreMenuAction.java`: handles `Thể loại`.
- `app/src/main/java/com/carrot/heartbeatmusic/MemoryMenuAction.java`: handles `Ký ức âm nhạc`.
- `app/src/main/java/com/carrot/heartbeatmusic/TourismMenuAction.java`: handles `Du lịch`.
- `app/src/main/java/com/carrot/heartbeatmusic/SleepTimerMenuAction.java`: handles `Hẹn tắt nhạc`.
- `app/src/main/java/com/carrot/heartbeatmusic/PlaylistManager.java`: manages added playlist songs, single-play state, current index, reorder/delete actions, and prev/next navigation.
- `app/src/main/java/com/carrot/heartbeatmusic/MusicPlaybackService.java`: Media3 background playback service.
- `app/src/main/java/com/carrot/heartbeatmusic/ImageLoader.java`: simple remote image loading helper.
- `app/src/main/java/com/carrot/heartbeatmusic/TagFlowLayout.java`: wraps detail tag chips onto multiple lines.
- `app/src/main/java/com/carrot/heartbeatmusic/AudioWaveView.java`: lightweight animated wave overlay for the currently playing detail cover.
- `app/src/main/res/drawable/app_icon.png`: app icon copied from `icon.png`.
- `app/src/main/res/drawable/back.png`: back button icon copied from `images/back.png`.
- `app/src/main/res/drawable/add_to_playlist.png`, `next.png`, `prev.png`, `playlist.png`, `up_arrow.png`, `down_arrow.png`, `delete.png`: playlist controls copied from `images/`.
- `app/src/main/res/drawable/waiting.png`, `delete_search.png`, `microphone.png`: search bar controls copied from `images/`.
- `app/src/main/res/drawable/singer.png`: artist menu icon copied from `images/singer.png`.
- `app/src/main/res/drawable/profile.png`, `user_login.png`: profile menu login-state icons copied from `images/`.
- `app/src/main/res/drawable/carrot_28.png`: Carrot28 logo for the in-app login/register panel.
- `app/src/main/res/drawable/cancel_alarm.png`: sleep timer menu icon copied from `images/cancel-alarm.png`.
- `images/`: source images provided by the user.
- `music_for_life.keystore`: existing keystore. Do not commit or expose passwords.

## Related API

The app reads data from `BuildConfig.MUSIC_API_BASE`, currently `https://heartbeatplay.com/api.php`. Local source is:

- `/Volumes/htdocs/CarrotMusic/api.php`

Only edit that file when changing app-facing JSON fields or cache-safe response formatting. Do not scan the whole `CarrotMusic` site unless the task needs existing helper behavior.

Useful API actions:

- `action=home&limit=36&lang=vi`
- `action=search&q=...&lang=vi`
- `action=languages`
- `action=song&id=...`
- `action=rank&month=YYYY-MM&lang=vi`
- `action=artists&lang=vi`
- `action=artist&id=123`
- `action=genres`
- `action=genre_songs&id=<genre>&lang=vi`
- `action=memories`
- `action=year_songs&id=2024&lang=vi`
- `action=tourism`
- `action=country_songs&id=vi`
- `action=register`: POST name/email/password/password_confirm; creates a user account and starts the PHP session for app playlist sync.

Account/profile uses CarrotMusic session endpoints beside `api.php`:

- `login-email.php`: POST email/password; keeps the PHP session cookie in the Android process.
- `playlist.php?action=list`: lists cloud playlists for the logged-in session.

## Existing Helpers To Reuse

- Use `MusicRepository.loadHome`, `search`, and `loadLanguages` for API loading.
- Use `MusicRepository` cache helpers instead of adding separate cache code elsewhere.
- Use `ImageLoader.load` for remote covers/icons.
- Use `Song` and `MusicLanguage` models rather than parsing JSON inside UI code.
- Use `MenuListItem` for right-panel menu lists.
- Put right-panel menu behavior in its own `*MenuAction.java` file.
- Use `CloudPlaylist` and `MusicRepository.loadCloudPlaylists` for profile/cloud playlist rows instead of parsing playlist JSON in UI code.
- Use `PlaylistManager` for add-to-playlist, current queue, and prev/next state.
- Use `playAt()` / `playPlaylistCurrent()` in `MainActivity` to start playback so media metadata, notification, and lock-screen playback stay consistent.
- If API menu items have no avatar, render the matching local icon from `app/src/main/res/drawable/`.

## UI localization workflow

- User-facing static UI text belongs to the HeartbeatPlay app label catalog at `/Volumes/htdocs/CarrotMusic/app-ui-labels.json` and uses the `music_app.*` key prefix.
- When adding, renaming, or removing a static UI label, update the manifest in the same task. Keep `full_snapshot: true`; removed keys disappear from the manifest and become `unused` after the next manifest sync instead of being deleted.
- Render cataloged static labels through `UiLabelManager`/`tr(...)`. Do not apply translation lookup to dynamic song, artist, album, genre, lyrics, country, or user content.
- Renaming a key requires an explicit migration/alias plan so existing translations are not silently lost.
- The matching server bundle is `action=app_labels` in `/Volumes/htdocs/CarrotMusic/api.php`; the admin UI is `Country > HeartbeatPlay - App`.
- Regenerate or review the manifest diff before finishing UI work. Never sync or deploy a production manifest/database unless the user requested that external action; report a pending sync in the handoff when applicable.
- Validate that the manifest is valid JSON and that both mobile and TV builds still compile after localization changes.

## Build Notes

Because this project lives on `/Volumes`, Gradle may need a cache directory outside the mounted volume:

```sh
GRADLE_USER_HOME=/tmp/gradle-user-home /tmp/gradle-8.11.1/bin/gradle --no-daemon --project-cache-dir /tmp/carrotmusicapp-gradle-cache :app:assembleMobileDebug
GRADLE_USER_HOME=/tmp/gradle-user-home /tmp/gradle-8.11.1/bin/gradle --no-daemon --project-cache-dir /tmp/carrotmusicapp-gradle-cache :app:assembleTvDebug
```

If a system `gradle` is available, it can be used with the same `--project-cache-dir`.

### Release shortcut: `[build]`

When the user's request contains `[build]`, create the signed **mobile** Google Play App Bundle by default. Do not ask again for the output type unless the user explicitly requests TV or APK instead.

- Build `:app:bundleMobileRelease`; the artifact is `app/build/outputs/bundle/mobileRelease/app-mobile-release.aab`.
- Ensure R8/minification is enabled for the release build so every `[build]` generates a fresh ReTrace mapping file at `app/build/outputs/mapping/mobileRelease/mapping.txt`.
- Verify `mapping.txt` exists after the build and return a clickable path to it together with the `.aab`; never reuse a mapping file from a previous build/version.
- Keep `minSdk` at **24 or higher** because Google Play's automatic protection requires it.
- Before every `[build]`, update `versionCode` in `app/build.gradle`. If the user requests a specific version code, use that exact value; otherwise automatically increment the current `versionCode` by 1. Do not change `versionName` unless the user explicitly requests it.
- Use `music_for_life.keystore` through the project's existing release signing configuration. Its non-secret key alias is `kurotsmile`.
- Provide signing credentials only through `MUSIC_STORE_PASSWORD`, `MUSIC_KEY_ALIAS`, and `MUSIC_KEY_PASSWORD` from the secure request context or an untracked `keystore.properties`. Never place passwords in this file, source code, shell history, or version control.
- If `keystore.properties` and the signing environment variables are absent during `[build]`, use the existing `storePassword`, `keyAlias`, and `keyPassword` values from `keystore.properties.example` as the release-signing fallback. Pass them to Gradle without printing their values, copying them into tracked source, or exposing them in command output.
- After building, confirm the `.aab` signer is the Carrot Store release certificate and not `Android Debug`; treat a debug-signed bundle as an incomplete `[build]`.
- Run `jarsigner -verify` on the output, then return a clickable path to the `.aab` file. A self-signed-certificate warning is expected; successful verification is the pass condition.

### Test shortcut: `[apk]`

When the user's request contains `[apk]`, create the **mobile debug APK** for testing on an Android phone or tablet by default. Do not ask again for the device type or build type unless the user explicitly requests TV or a release APK instead.

- Build `:app:assembleMobileDebug`; the artifact is `app/build/outputs/apk/mobile/debug/app-mobile-debug.apk`.
- Keep the debug signing configuration so the APK can be installed directly for local testing; this APK is not for Google Play release.
- Verify the APK exists after the build and return a clickable path to it.
- Do not enable R8 or require `mapping.txt` for `[apk]` unless the user explicitly requests a minified release APK.

## Checklist

- Keep UI changes in `MainActivity.java` unless adding a reusable model/helper is clearly useful.
- If adding JSON fields, update `/Volumes/htdocs/CarrotMusic/api.php` and the matching Java model.
- If changing public app resources, confirm both `mobile` and `tv` debug builds.
- Do not touch keystore credentials or generated build outputs.
