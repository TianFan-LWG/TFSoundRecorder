# TF录音机 / TFRecord

一个纯净的安卓录音工具：可以录手机里播放的声音，也可以录麦克风，或者两者一起录。
界面支持简体中文和 English，随时切换，立即生效。

- 包名：`com.tf.soundrecorder`
- 当前版本：v1.0
- 系统要求：Android 10（Android 10.0 / API 29）及以上
- 安装包：[TFSoundRecorder.apk](./TFSoundRecorder.apk)（Release 页也可下载）
- 没有广告、不联网、不收集任何个人信息，录音只保存在你自己的手机里

---

## 四种录制模式

打开 App 后，在首页上方选择一种模式，再点圆形的「开始」按钮。

| 模式 | 录什么 | 典型用途 |
| --- | --- | --- |
| 系统声音 | 录其他 App 正在播放的声音（不含麦克风） | 录视频里的配乐、语音、网课声音 |
| 麦克风 | 录手机麦克风收到的声音（不含系统声音） | 录会议、当面讲话、环境音 |
| 混合录制 | 系统声音 + 麦克风同时录，两者合成一条 | 录游戏解说、边看视频边讲解 |
| 指定 App | 只录某一个 App 的声音（需要 Android 14 及以上） | 只想录某个 App 的音频，不要其他声音 |

录制过程中会显示计时和一条常驻通知，通知里也能直接点「停止」。
停止后文件立刻保存，首页列表里可以直接播放、分享或删除。

## 设置

首页右上角「设置」进入，包含两项：

### 1. 语言

- 跟随系统 / 简体中文 / English
- 点一下立即生效，不需要重启 App。

### 2. 录制质量

| 选项 | 采样率 / 位深 / 声道 | 大约码率 | 说明 |
| --- | --- | --- | --- |
| 标准 | 44.1 kHz · 16 位 · 立体声 | ≈ 1411 kbps | 默认档，兼容性最好，一分钟约 10 MB |
| 高质量 | 48 kHz · 16 位 · 立体声 | ≈ 1536 kbps | 细节最多，文件最大，一分钟约 11 MB |
| 小体积 | 44.1 kHz · 16 位 · 单声道 | ≈ 706 kbps | 体积约为立体声的一半，一分钟约 5 MB |

- 文件格式统一是 WAV（无压缩，音质不损失，通用播放器都能放）。
- 质量选择只影响之后的新录音，已有录音不会被改动。
- 质量在每次点「开始」时生效，所以可以先切质量再录。

## 录音保存在哪里

手机存储的 `音乐/TFSoundRecorder/` 目录，文件名形如 `录音_20261224_004115.wav`
（英文界面下是 `Recording_...wav`）。

用系统的「文件管理」或「音乐」类 App 都能找到；也可以在 App 首页列表里直接管理。

## 状态栏快捷面板（一键录音）

把「录音」磁贴放进下拉的快捷面板后，不用打开 App 就能开始 / 停止录音：

1. 从屏幕顶部下拉两次，进入快捷设置面板（有些手机是下拉后点右上角铅笔图标）。
2. 找到「录音」磁贴（图标是一个话筒），拖动到面板里。
3. 点一下就按「上次使用的模式」开始录音，磁贴会变成「停止录音」并高亮。
4. 再点一下即可停止，文件同样会自动保存到音乐目录。

**第一次使用有两点系统限制，属于安卓的安全机制，不是 App 的问题：**

- 如果上次选的是「系统声音 / 混合录制 / 指定 App」，点磁贴后系统会弹出一次授权窗口
  （“要开始使用 TF录音机录制或播放吗？”），点「开始」才会真正开始录。这个授权每次录音都要确认一次，安卓不允许跳过。
- 如果录音权限还没给过，第一次点磁贴会提示先打开 App 并允许麦克风权限。

## 权限说明

| 权限 | 为什么需要 |
| --- | --- |
| 麦克风（录音） | 麦克风、混合录制模式需要 |
| 屏幕内容录制授权 | 系统声音、混合录制、指定 App 模式需要（每次录音由系统弹窗确认） |
| 通知 | 录音时显示常驻通知，通知里有「停止」按钮 |
| 前台服务 | 熄屏或切到别的 App 时继续录音 |

## 已知限制

- **受版权保护的 App 无法录制。** 网易云音乐、部分视频网站等会对音频加保护，录出来是无声的，这是系统层面的限制。
- 系统声音只能录到“允许被其他 App 捕获”的声音；部分游戏 / 通话类 App 会主动禁止被录。
- 通话过程中的声音、以及部分机型的系统级音效无法录制。
- 「指定 App」需要 Android 14 及以上；本机系统版本不够时该选项会提示不支持。
- 录音过程中屏幕录制授权不能撤销，若在系统里手动停止录屏，本次录音会提前结束。
- 录音文件是无压缩 WAV，比较占空间，长时间录制请留意手机剩余容量。

## 源码结构

纯 Java + 原生 View，没有第三方依赖。

```
app/src/main/java/com/tf/soundrecorder/
├─ MainActivity.java          首页：模式选择、计时、录音列表（播放/分享/删除）
├─ SettingsActivity.java      设置页：语言、录制质量
├─ RecordingService.java      前台服务：持有录音会话、通知、保存文件
├─ AudioCapture.java          采集引擎：系统声音 / 麦克风 / 混音
├─ WavWriter.java             WAV 文件写入（定期刷新文件头，异常中断也能播放）
├─ RecordingStore.java        写入系统媒体库、查询列表、解析时长
├─ LocaleHelper.java          应用内语言切换
├─ Prefs.java                 设置项存储（语言、质量、上次模式）
├─ RecordingTileService.java  快捷面板磁贴
└─ TileLaunchActivity.java    磁贴的透明中转页（处理系统授权后立即退出）

app/src/main/res/
├─ layout/activity_main.xml      首页布局
├─ layout/activity_settings.xml  设置页布局
├─ values/strings.xml            简体中文文案
└─ values-en/strings.xml         英文文案
```

## 构建方式

需要 JDK 17 及以上、Android SDK（compileSdk 35）。

```bash
# 命令行构建 debug 安装包
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
```

产物路径：`app/build/outputs/apk/debug/TFSoundRecorder.apk`。
用 `adb install -r TFSoundRecorder.apk` 或直接拷贝到手机上安装。

工程主要配置：AGP 8.9.2 / Gradle 8.13 / minSdk 29 / targetSdk 35 / Java 17。

---

## English summary

TFRecord is a minimal Android sound recorder (Java, no third-party libraries).

- **Modes:** system audio, microphone, both mixed, or a single app (Android 14+).
- **Settings:** in-app language (System / 简体中文 / English, applied instantly) and recording quality
  (44.1 kHz stereo ≈1411 kbps, 48 kHz stereo ≈1536 kbps, 44.1 kHz mono ≈706 kbps).
- **Files:** WAV, saved to `Music/TFSoundRecorder/`; play, share or delete them inside the app.
- **Quick Settings tile:** start/stop recording without opening the app. The system asks for screen-capture
  consent every time a system-audio recording starts — that prompt cannot be skipped by design.
- **Requirements:** Android 10 (API 29) or newer; Android 14+ for the single-app mode.
- **Limitations:** DRM-protected apps record silence; some apps opt out of audio capture entirely.
- **Build:** `./gradlew assembleDebug` → `app/build/outputs/apk/debug/TFSoundRecorder.apk`.
