# TF录音机

一个纯净的安卓录音工具：可以录手机里播放的声音，也可以录麦克风，或者两者一起录。
界面支持简体中文和 English，随时切换，立即生效。

> English version: [README.en.md](./README.en.md)

- 包名：`com.tf.soundrecorder`
- 当前版本：v1.2
- 系统要求：Android 10（API 29）及以上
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

## 快捷入口：不用回到 App 也能录音

一共有三个入口，都按 App 里上次选好的模式录音。

### 1. 通知栏常驻按钮

打开一次 App 后，下拉通知列表就能看到一条「TF录音机」通知，上面直接有「开始录音」按钮
（不用点开通知展开，按钮第一种状态下就看得见、点得动）。

- 点一下就开始录，不用打开 App；
- 录音中这条通知会变成「正在录音 · 计时 · 当前模式」，按钮变成「停止录音」；
- 停止后自动回到「开始录音」状态，随时可以再录。

第一次打开 App 时，系统会问是否允许发送通知（Android 13 起才有这个询问），点「允许」即可。
如果当时点了「不允许」，通知栏按钮就看不到，但 App 内录音、快捷磁贴、悬浮球仍然可用；
想补开可以到 系统设置 → 应用 → TF录音机 → 通知 里打开。

### 2. 状态栏快捷面板（磁贴）

典型用法：打开一次 App → 切到后台去用别的 App → 下拉状态栏 → 直接点「录音 / 停止录音」。

首次打开 App 时会自动帮你把磁贴加进面板：

- **Android 13 及以上**：屏幕会弹出「要将 TF录音机 添加到快捷设置吗？」的小窗，点「添加」，
  下拉面板里就会出现「录音」按钮。
- **Android 12 及以下**：系统不提供“自动添加”的能力，App 会提示你手动添加一次：
  下拉通知栏 → 点「编辑」（铅笔图标） → 把「录音」拖进面板。
- 如果当时点了「取消」，之后也可以在面板的编辑页里手动添加，不影响使用。
- 面板里按钮很多时，系统会把新加的「录音」放在最后一页。点面板里的「编辑」（铅笔图标），
  把它拖到第一页，以后下拉一次就能看到。

添加好以后：

1. 点一下「录音」按上次在 App 里选的模式开始录，磁贴会变成「停止录音」并高亮；
2. 再点一下停止，文件同样自动保存到音乐目录。

### 3. 桌面悬浮球

设置 → 快捷入口 → 打开「悬浮窗」。第一次打开会跳到系统的「显示在其他应用上层」页面，
把里面的开关打开（只有这一步需要手动点一下），返回后桌面上就会出现一个圆形按钮。

- 点一下开始录音，圆形变成方块；再点一下停止；
- 按住可以拖到任意位置，松手会自动贴到最近的屏幕边缘，并缩小、变半透明，尽量不挡内容；
  手指一按就恢复正常大小；
- 在设置里关掉「悬浮窗」，按钮立刻消失。

**系统限制：** 只要上次选的是「系统声音 / 混合录制 / 指定 App」，不管从哪个入口开始录，
系统都会弹一次授权窗（“要开始使用 TF录音机录制或播放吗？”），点「开始」才会真正开始录。
这个确认每次录音都要点一次，安卓不允许跳过。等授权时通知里会显示「正在等待系统确认…」，
点取消也没有副作用，会马上回到可开始状态。

## 权限说明

| 权限 | 为什么需要 |
| --- | --- |
| 麦克风（录音） | 麦克风、混合录制模式需要 |
| 屏幕内容录制授权 | 系统声音、混合录制、指定 App 模式需要（每次录音由系统弹窗确认） |
| 通知 | 显示常驻的「开始 / 停止录音」按钮和录音状态；不开启时其它入口仍可用 |
| 显示在其他应用上层 | 桌面悬浮球需要，只有开启悬浮窗时才会申请 |
| 前台服务 | 熄屏或切到别的 App 时继续录音 |


## 已知限制

- **受版权保护的 App 无法录制。** 网易云音乐、部分视频网站等会对音频加保护，录出来是无声的，这是系统层面的限制。
- 系统声音只能录到“允许被其他 App 捕获”的声音；部分游戏 / 通话类 App 会主动禁止被录。
- 通话过程中的声音、以及部分机型的系统级音效无法录制。
- 「指定 App」需要 Android 14 及以上；本机系统版本不够时该选项会提示不支持。
- 录音过程中屏幕录制授权不能撤销，若在系统里手动停止录屏，本次录音会提前结束。
- 录音文件是无压缩 WAV，比较占空间，长时间录制请留意手机剩余容量。
- 通知栏和悬浮球依赖系统的通知权限、悬浮窗权限；系统清理后台较激进的机型上，App 被彻底清理后入口会暂时消失，重新打开一次 App 即可恢复。

## 源码结构

纯 Java + 原生 View，没有第三方依赖。

```
app/src/main/java/com/tf/soundrecorder/
├─ MainActivity.java          首页：模式选择、计时、录音列表（播放/分享/删除）、首次启动的权限与磁贴提示
├─ SettingsActivity.java      设置页：语言、录制质量、悬浮窗开关
├─ RecordingService.java      前台服务：常驻通知（开始/停止按钮）、录音会话、保存文件
├─ FloatingRecorder.java      桌面悬浮球：可拖动、贴边收缩
├─ AudioCapture.java          采集引擎：系统声音 / 麦克风 / 混音
├─ WavWriter.java             WAV 文件写入（定期刷新文件头，异常中断也能播放）
├─ RecordingStore.java        写入系统媒体库、查询列表、解析时长
├─ LocaleHelper.java          应用内语言切换
├─ Prefs.java                 设置项存储（语言、质量、上次模式、悬浮窗开关等）
├─ RecordingTileService.java  快捷面板磁贴
└─ QuickLaunchActivity.java   快捷入口（通知/磁贴/悬浮球）共用的透明中转页，处理授权后立即退出

app/src/main/res/
├─ layout/activity_main.xml      首页布局
├─ layout/activity_settings.xml  设置页布局
├─ values/strings.xml            简体中文文案（默认语言）
├─ values-en/strings.xml         英文文案
└─ xml/locales_config.xml        支持的语言清单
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

## 附录：怎么再加一门语言（以日语为例）

App 里看到的每一句话，都写在 `app/src/main/res/` 下面按语言分开的 `strings.xml` 里。想加一门新语言，
就是「准备一份新的翻译文件 + 在设置页里多放一个选项」。整个过程不用写逻辑代码，照着下面四步做即可。

### 第一步：复制一份翻译文件

1. 打开 `app/src/main/res/values-en/strings.xml`（英文版），把里面内容全部复制。
2. 在同级目录新建文件夹 `values-ja`（`ja` 是日语的语言代码），在里面新建文件 `strings.xml`，粘贴刚复制的内容。
3. 逐条把每行中间的英文换成日语。**只改引号里的文字，`name="..."` 里的名字一个字符都不要动。**

目录名的写法是 `values-` 加语言代码，常用代码如下：

| 语言 | 目录名 | 语言代码 |
| --- | --- | --- |
| 简体中文 | `values` 或 `values-zh` | zh |
| 英文 | `values-en` | en |
| 日语 | `values-ja` | ja |
| 韩语 | `values-ko` | ko |
| 法语 | `values-fr` | fr |
| 德语 | `values-de` | de |
| 西班牙语 | `values-es` | es |
| 繁体中文（台湾） | `values-zh-rTW` | zh-rTW |

注意：日语是 `ja`，不是 `jp`；代码写错不会报错，但那门语言永远不会显示出来，属于最容易踩的坑。

### 第二步：告诉系统 App 支持这门语言

打开 `app/src/main/res/xml/locales_config.xml`，在最后一行 `<locale android:name="en" />` 后面加一行：

```xml
<locale android:name="ja" />
```

不加这一行，手机系统「设置 → 应用 → TF录音机 → 语言」里就看不到日语选项。

### 第三步：在设置页的语言列表里加一个选项（改 4 个文件）

1. **`app/src/main/res/layout/activity_settings.xml`**
   找到 `android:id="@+id/row_language_en"` 开头的那个 `<LinearLayout>`（英文选项那一整段），整段复制一份接在后面，
   把里面的 `row_language_en` 改成 `row_language_ja`，`@string/language_en` 改成 `@string/language_ja`，
   `@string/language_en_desc` 改成 `@string/language_ja_desc`。

2. **`app/src/main/res/values/strings.xml` 和 `app/src/main/res/values-en/strings.xml`**（两份都要加）
   各加两条，语言名字一般写成它自己的样子，说明文字跟随当前界面语言：

   中文文件里：

   ```xml
   <string name="language_ja">日本語</string>
   <string name="language_ja_desc">日本語で表示</string>
   ```

   英文文件里：

   ```xml
   <string name="language_ja">日本語</string>
   <string name="language_ja_desc">Show the app in Japanese</string>
   ```

3. **`app/src/main/java/com/tf/soundrecorder/Prefs.java`**
   仿照现有的 `static final String LANGUAGE_EN = "en";`，加一行 `static final String LANGUAGE_JA = "ja";`；
   再在 `language()` 方法里那句 `if (LANGUAGE_ZH.equals(value) || LANGUAGE_EN.equals(value))` 的括号中补上
   `|| LANGUAGE_JA.equals(value)`，让这个选择能被记住。

4. **`app/src/main/java/com/tf/soundrecorder/SettingsActivity.java`**（四处小改动）
   - 顶部加字段：`private View rowLanguageJa;`
   - `onCreate` 里加：`rowLanguageJa = findViewById(R.id.row_language_ja);`
   - `onCreate` 里加点击：`rowLanguageJa.setOnClickListener(v -> onLanguageSelected(Prefs.LANGUAGE_JA));`
   - `refreshLanguageRows()` 里加：`setRowSelected(rowLanguageJa, Prefs.LANGUAGE_JA.equals(language));`

### 第四步：重新打包并检查

重新构建安装包（见上一节「构建方式」），装到手机上打开「设置」，会多出「日本語」这一项，点一下界面立刻变日语。

### 容易漏掉的地方

- **两份文件的条目必须一一对应**：现在是每种语言 91 条，缺哪条就会退回显示中文原文。
- **带占位符的句子不能改占位符**：像 `%1$s`、`%1$d` 是运行时要填进去的内容（比如文件名、时长），
  必须原样保留、数量一致，否则可能打包失败或显示成一串乱码。
- **`app_name` 决定桌面图标下的名字**，别忘记翻译（例如日语写成 `TFレコーダー`）。
- **`file_name_prefix` 是录音文件名前缀**，翻成别的文字会让文件名难辨认，建议保持不动。
- **通知栏、悬浮球、快捷磁贴的提示语也在这两份文件里**，不要只翻译首页那几句。
- **系统语言切到新语言时**，App 选「跟随系统」会自动用新文案；想单独指定就去设置页选。
- **繁体/地区版本**要单独建目录（`values-zh-rTW`），并在设置页各加一行，不能和简体共用一份。
- 加完语言后，顺手把「界面语言」「录音质量」这些选项文字也检查一遍，确认没被截断（长语言容易换行）。
