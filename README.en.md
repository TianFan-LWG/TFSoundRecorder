# TFRecord

A clean Android sound recorder: record what your phone plays, record the microphone, or record both at once.
The interface supports English and 简体中文, and switching takes effect immediately.

> 中文说明：[README.md](./README.md)

- Package name: `com.tf.soundrecorder`
- Current version: v1.2
- Requires Android 10 (API 29) or newer
- Installer: [TFSoundRecorder.apk](./TFSoundRecorder.apk) (also available on the Releases page)
- No ads, no network access, no personal data collected — recordings stay on your phone

---

## Four recording modes

Open the app, choose a mode at the top of the home screen, then tap the round **Start** button.

| Mode | What it records | Typical use |
| --- | --- | --- |
| System audio | Audio played by other apps (microphone excluded) | Music or speech inside a video, online classes |
| Microphone | Sound picked up by the phone (no system audio) | Meetings, in-person talks, ambient sound |
| Mixed | System audio + microphone combined into one track | Game commentary, narrating over a video |
| Single app | Audio from one specific app only (Android 14+) | Record one app without any other sound |

While recording you get an on-screen timer and a persistent notification with its own **Stop** button.
When you stop, the file is saved right away and appears in the home list, where you can play, share or delete it.

## Settings

Open **Settings** from the top-right corner of the home screen. It has two sections:

### 1. Language

- Follow system / 简体中文 / English
- Changes apply instantly, no restart needed.

### 2. Recording quality

| Option | Sample rate / bit depth / channels | Approx. bitrate | Notes |
| --- | --- | --- | --- |
| Standard | 44.1 kHz · 16-bit · stereo | ≈ 1411 kbps | Default, best compatibility, about 10 MB per minute |
| High | 48 kHz · 16-bit · stereo | ≈ 1536 kbps | Most detail, largest files, about 11 MB per minute |
| Compact | 44.1 kHz · 16-bit · mono | ≈ 706 kbps | About half the size of stereo, about 5 MB per minute |

- All files are WAV (uncompressed, lossless, playable everywhere).
- The quality applies to new recordings only; existing files are untouched.
- Quality is read each time you tap **Start**, so you can switch before recording.

## Where recordings are saved

In the phone storage folder `Music/TFSoundRecorder/`, with names like `Recording_20261224_004115.wav`
(`录音_...wav` in the Chinese interface).

You can find them with the system Files app or any music player, and manage them directly in the app's list.

## Quick access without opening the app

There are three entry points, and all of them use the mode last selected in the app.

### 1. Persistent notification

After you open the app once, pull down the notification list and you will see a TFRecord notification with a
**Start recording** button — the button is visible and tappable without expanding the notification first.

- Tap it to start recording without opening the app.
- While recording, the notification turns into "Recording · timer · current mode" and the button becomes
  **Stop recording**.
- After stopping it goes back to the **Start recording** state, ready for the next take.

The first time you open the app, Android asks whether it may send notifications (Android 13 and newer). Tap
**Allow**. If you tapped *Don't allow*, the notification button will be missing, but in-app recording, the Quick
Settings tile and the floating button all still work; you can enable notifications later in
Settings → Apps → TFRecord → Notifications.

### 2. Quick Settings tile

The usual flow: open the app once → switch to another app → pull down the status bar → tap **Record / Stop recording**.

On first launch the app offers to add the tile for you:

- **Android 13 and newer:** a system window asks whether to add TFRecord to Quick Settings. Tap **Add** and the
  **Record** button appears in the panel.
- **Android 12 and older:** the system provides no automatic way, so the app tells you to add it once by hand:
  pull down the notification shade → tap **Edit** (pencil icon) → drag **Record** into the panel.
- If you tapped Cancel earlier, you can still add it later from the panel's edit page — nothing is blocked.
- When the panel already holds many tiles, the system puts the new **Record** tile on the last page.
  Tap **Edit** (pencil icon) and drag it to the first page so one pull-down is enough.

Once added:

1. Tap **Record** to start with the mode last selected in the app; the tile switches to **Stop recording** and highlights.
2. Tap again to stop; the file is saved to the music folder as usual.

### 3. Floating button

Go to Settings → Quick access and turn on **Floating button**. The first time this jumps to the system
"Display over other apps" page — enable the switch there (this one manual step is required by Android), come back,
and a round button appears on the home screen.

- Tap it once to start recording — the circle turns into a square; tap again to stop.
- Hold and drag it anywhere; on release it snaps to the nearest screen edge, shrinks and becomes semi-transparent
  so it does not cover content. Touching it restores full size.
- Turn **Floating button** off in Settings and the button disappears immediately.

**System rule:** whenever the selected mode is *System audio*, *Mixed* or *Single app*, starting from any entry
point shows the system consent window ("Start recording or casting with TFRecord?"). Recording begins only after
you tap **Start**, and Android requires this confirmation every time. While waiting, the notification shows
"Waiting for system confirmation…"; cancelling is harmless and returns to the ready state at once.

## Permissions

| Permission | Why it is needed |
| --- | --- |
| Microphone (record audio) | Microphone and Mixed modes |
| Screen content capture consent | System audio, Mixed and Single app modes (confirmed by the system every time) |
| Notifications | Shows the persistent Start / Stop button and the recording status; other entry points keep working without it |
| Display over other apps | Needed by the floating button, requested only when you turn it on |
| Foreground service | Keeps recording while the screen is off or another app is open |

## Known limitations

- **DRM-protected apps cannot be recorded.** Apps such as some music and video services protect their audio, so the
  recording is silent. This is a system-level restriction.
- System audio capture only includes sound that apps allow to be captured; some games and calling apps opt out.
- Audio during phone calls and some device-level sound effects cannot be recorded.
- *Single app* mode requires Android 14 or newer; on older systems the option reports that it is unsupported.
- Screen capture consent cannot be revoked in the middle of a recording; stopping screen capture in the system ends
  the recording early.
- Recordings are uncompressed WAV and therefore large — watch the free storage for long sessions.
- The notification and floating button rely on the notification and "display over other apps" permissions.
  On phones that aggressively clear background apps, the entry points may disappear after the app is killed;
  open the app once to bring them back.

## Source layout

Plain Java with Android Views, no third-party dependencies.

```
app/src/main/java/com/tf/soundrecorder/
├─ MainActivity.java          Home: mode selection, timer, list (play/share/delete), first-launch prompts
├─ SettingsActivity.java      Settings: language, recording quality, floating button switch
├─ RecordingService.java      Foreground service: persistent notification (start/stop), recording session, saving
├─ FloatingRecorder.java      Draggable floating button that snaps to the screen edge
├─ AudioCapture.java          Capture engine: system audio / microphone / mixing
├─ WavWriter.java             WAV writer (refreshes the header so interrupted files still play)
├─ RecordingStore.java        MediaStore publishing, listing, duration parsing
├─ LocaleHelper.java          In-app language switching
├─ Prefs.java                 Stored settings (language, quality, last mode, floating switch, …)
├─ RecordingTileService.java  Quick Settings tile
└─ QuickLaunchActivity.java   Shared transparent helper for notification/tile/floating entries

app/src/main/res/
├─ layout/activity_main.xml      Home screen layout
├─ layout/activity_settings.xml  Settings screen layout
├─ values/strings.xml            Simplified Chinese strings (default)
├─ values-en/strings.xml         English strings
└─ xml/locales_config.xml        List of supported languages
```

## Building

Requires JDK 17+ and the Android SDK (compileSdk 35).

```bash
# Build a debug APK from the command line
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
```

Output: `app/build/outputs/apk/debug/TFSoundRecorder.apk`.
Install with `adb install -r TFSoundRecorder.apk` or copy it to the phone.

Project setup: AGP 8.9.2 / Gradle 8.13 / minSdk 29 / targetSdk 35 / Java 17.

## Appendix: adding another language (Japanese as the example)

Every sentence you see in the app lives in the per-language `strings.xml` files under `app/src/main/res/`.
Adding a language means "prepare one new translation file + add one option to the settings list".
No logic code is involved — four steps, in order.

### Step 1: copy a translation file

1. Open `app/src/main/res/values-en/strings.xml`, select everything and copy it.
2. Create a sibling folder `values-ja` (`ja` is the language code for Japanese), add a file named `strings.xml`
   inside it, and paste.
3. Replace the English text on each line with Japanese. **Only change the text inside the quotes; never touch the
   `name="..."` part.**

Folder names are `values-` plus a language code. Common ones:

| Language | Folder | Code |
| --- | --- | --- |
| Simplified Chinese | `values` or `values-zh` | zh |
| English | `values-en` | en |
| Japanese | `values-ja` | ja |
| Korean | `values-ko` | ko |
| French | `values-fr` | fr |
| German | `values-de` | de |
| Spanish | `values-es` | es |
| Traditional Chinese (Taiwan) | `values-zh-rTW` | zh-rTW |

Note: Japanese is `ja`, not `jp`. A wrong code throws no error — the language simply never appears, which is the
easiest trap to fall into.

### Step 2: tell the system the app supports it

Open `app/src/main/res/xml/locales_config.xml` and add one line after the existing entries:

```xml
<locale android:name="ja" />
```

Without this line, the phone's own "Settings → Apps → TFRecord → Language" page will not list Japanese.

### Step 3: add an option to the settings list (four files)

1. **`app/src/main/res/layout/activity_settings.xml`**
   Find the `<LinearLayout>` block that starts with `android:id="@+id/row_language_en"`, copy the whole block, paste it
   right after itself, then rename `row_language_en` to `row_language_ja`, `@string/language_en` to
   `@string/language_ja`, and `@string/language_en_desc` to `@string/language_ja_desc`.

2. **Both `app/src/main/res/values/strings.xml` and `values-en/strings.xml`** — add two entries to each. A language
   name is usually written in its own script; the description follows the current UI language.

   In the Chinese file:

   ```xml
   <string name="language_ja">日本語</string>
   <string name="language_ja_desc">日本語で表示</string>
   ```

   In the English file:

   ```xml
   <string name="language_ja">日本語</string>
   <string name="language_ja_desc">Show the app in Japanese</string>
   ```

3. **`app/src/main/java/com/tf/soundrecorder/Prefs.java`**
   Mirror the existing `static final String LANGUAGE_EN = "en";` with `static final String LANGUAGE_JA = "ja";`,
   then add `|| LANGUAGE_JA.equals(value)` inside the `if (LANGUAGE_ZH.equals(value) || LANGUAGE_EN.equals(value))`
   check in `language()` so the choice is remembered.

4. **`app/src/main/java/com/tf/soundrecorder/SettingsActivity.java`** (four small edits)
   - add a field: `private View rowLanguageJa;`
   - in `onCreate`: `rowLanguageJa = findViewById(R.id.row_language_ja);`
   - in `onCreate`: `rowLanguageJa.setOnClickListener(v -> onLanguageSelected(Prefs.LANGUAGE_JA));`
   - in `refreshLanguageRows()`: `setRowSelected(rowLanguageJa, Prefs.LANGUAGE_JA.equals(language));`

### Step 4: rebuild and check

Rebuild the APK (see "Building" above), install it, open Settings — a "日本語" row appears, and tapping it switches
the UI immediately.

### Easy-to-miss details

- **Both files must have the same entries**: 91 strings per language today; a missing one falls back to the Chinese text.
- **Never touch placeholders** such as `%1$s` or `%1$d` — they are filled at runtime (file name, duration). Keep them
  verbatim and keep the count identical, otherwise the build fails or the text renders garbled.
- **`app_name` is the label under the launcher icon** — translate it too (e.g. `TFレコーダー`).
- **`file_name_prefix` is the recording file name prefix**; translating it makes files harder to recognise, so leave it.
- **Notification, floating ball and tile hints are in the same files** — do not translate only the home screen.
- **System language** works automatically when the app is set to "Follow system"; pick the language explicitly in
  Settings otherwise.
- **Regional variants** need their own folder (`values-zh-rTW`) and their own row in Settings; they cannot share one file.
- After adding a language, re-check option rows in Settings for truncation — long words tend to wrap.
