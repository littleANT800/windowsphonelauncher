# Windows Phone Launcher for Android

## 中文定制分支

本分支基于 Gorjan Jovanovski 的 [Windows Phone Launcher](https://github.com/jovanovski/windowsphonelauncher)，加入简体中文界面、应用列表拼音索引、联系人拼音 T9、相册手势和磁贴等功能。

### 下载与安装

| 组件 | APK | 适用范围 |
| --- | --- | --- |
| Windows Phone 中文桌面 | [下载桌面 1.0.4-zh.19](https://github.com/littleANT800/windowsphonelauncher/releases/download/v1.0.4-zh.19/Windows-Phone-Launcher-1.0.4-zh.19.apk) | Android 10 及以上，可独立使用 |
| ColorOS 配套模块（可选） | [下载模块 0.14](https://github.com/littleANT800/wp-coloros-module/releases/download/v0.14/WP-Navigation-Turnstile-0.14-ColorOS17.apk) | 为状态栏、三键导航和系统转场添加 WP 样式 |

模块已在一加 Ace 6（PLQ110 国行）的 ColorOS 17.0.0.104 上验证。安装模块后，在 LSPosed 中勾选「系统桌面」和「系统界面」。完整系统版本、作用域包名和启用步骤见[模块 0.14 安装说明](https://github.com/littleANT800/wp-coloros-module/releases/tag/v0.14)。

### 中文版功能演示

| 中文首页与相册磁贴 | 应用列表的拼音索引 | 拨号盘的拼音 T9 |
| :--- | :--- | :--- |
| <img src="docs/preview/start.png" alt="中文磁贴首页，文件和照片磁贴上显示地球照片" width="210"> | <img src="docs/preview/app-index.png" alt="应用列表的 D 组里有电池、电话和短信" width="210"> | <img src="docs/preview/pinyin-t9.png" alt="在拨号盘输入 97，候选联系人显示张三" width="210"> |
| [选择一个相册](docs/preview/album-selection.png)，磁贴就只轮播其中的照片。打开「文件和照片」仍可浏览其他相册。 | [点字母跳到 D 组](docs/preview/index-jump.gif)，就能找到「电池」「电话」「短信」。 | 找「张三」时，[输入首字母 ZS 对应的 97，或全拼 ZHANGSAN 对应的 94264726](docs/preview/t9-entry.gif)，都能匹配。 |

| 内置相册手势 | ColorOS 17 操作中心（需配套模块） |
| :--- | :--- |
| <img src="docs/preview/gallery-gestures.gif" alt="在相册中横滑切换到地球照片，双击放大、再次双击还原，然后下拉返回缩略图" width="235"> | <img src="docs/preview/action-center.gif" alt="在 ColorOS 的显示设置里下拉，WP 操作中心跟随手指展开，显示快捷开关和两条示例通知" width="235"> |
| 横滑切换照片，双击放大或还原，下拉回到刚才的缩略图。相册也支持双指缩放和视频预览。 | 在系统「设置」里也能从顶部拉出快捷开关，继续下拉查看通知，上推收起。顶部保留 WP 状态栏，底部是 WP 三键导航。 |

<details>
<summary>观看从磁贴打开「设置」再返回桌面的转场（局部慢放）</summary>

<img src="docs/preview/window-turn.gif" alt="磁贴依次翻走，系统设置侧翻入场。返回时设置翻走，磁贴接着翻回" width="540">

这段一加 Ace 6 真机录屏取自屏幕中部，以半速播放，方便看清应用页面和桌面磁贴交接的顺序。

</details>

配套模块还支持 WP 风格的上推解锁。无密码解锁回桌面时，锁屏随手指上移，露出下面的磁贴首页。

桌面和相册画面录自运行 `1.0.4-zh.19` 的 Android 模拟器，联系人为演示数据。相册使用 [NASA 阿波罗任务照片](https://www.nasa.gov/image-article/apollo-17-blue-marble/)。操作中心和系统转场取自 ColorOS 17 适配期间的一加 Ace 6 真机录屏，通知为测试内容。

### 构建与更新

使用 JDK 21 和 Android SDK Platform 36，运行 `./gradlew :app:assembleDebug` 构建中文 APK，输出位于 `app/build/outputs/apk/debug/app-debug.apk`，包名为 `rocks.gorjan.gokiwp.zh`。运行 `./gradlew :app:testDebugUnitTest` 可执行单元测试。覆盖安装已有版本需要相同签名。

从 `1.0.4-zh.19` 起，桌面从[本 Fork 的 Releases](https://github.com/littleANT800/windowsphonelauncher/releases/latest) 检查更新。在内置 Welcome 的 about 页点击版本号即可手动检查。使用 `zh.18` 或更早本地测试版的用户，请先下载 APK 覆盖安装一次。原项目说明、作者署名及素材授权见下文、[LICENSE](LICENSE) 和 [NOTICE](NOTICE)。

### 支持维护者

用微信扫描下方赞赏码，可以支持 littleANT800 维护桌面中文版和 ColorOS 模块。在手机上浏览时，可以保存图片，再从微信「扫一扫」的相册中选择。

<img src="https://raw.githubusercontent.com/littleANT800/littleANT800/main/assets/wechat-reward.png" width="320" alt="littleANT800 的微信赞赏码">

也可以[请上游桌面原作者 Gorjan Jovanovski 喝杯咖啡](https://www.buymeacoffee.com/jovanovski)。

## 上游项目介绍

![Windows Launcher Preview](https://i.imgur.com/v9LR4vI.jpeg)

This is a Windows Phone 8.1 inspired launcher for Android 10+, which tries to faithfully recreate the Metro shell - the wall of live tiles, the app list, the three keys along the bottom - on modern phones. Feel free to grab a pre-compiled APK from the Releases tab or download and build the project yourself.

It is the sibling of [Windows Launcher](https://github.com/jovanovski/windowslauncher), which does the desktop era - 95, 98, 2000/ME, XP and Vista. Windows Phone started life as a theme inside that app and is its own app now, with its own application id, so the two can be installed side by side. If the desktop launcher is still on the phone, this one imports your Start screen from it on first run - tiles and their order, sizes, colours, the accent, the background and any icons you picked by hand. Both builds have to be signed with the same key for that to work.

<!-- TODO: drop a preview GIF and a couple of screenshots in here -->

## Features

### Start screen
- A vertically scrolling wall of live tiles. Hold one to enter edit mode and drag it in the same gesture, exactly as the phone did; every tile then shows an unpin button and a resize chevron.
- Three footprints and then some: small, medium and wide, plus one-row strips two to four cells across and two-column blocks three or four rows deep.
- Live tiles the shell provides: clock, calendar, weather, air quality, news, your camera roll turning over one picture at a time, and a mosaic of your contacts' faces.
- App tiles carry notification counts and the latest line the app posted, if you give the launcher notification access.
- A colour per tile or one accent for all of them, folders made by holding one tile over another, and a hidden set for the tiles you want off the wall but not off the phone.
- Third-party apps get a flat white glyph where they ship a themed (monochrome) icon or a notification silhouette, and their own artwork where they don't - which is what a real WP8.1 Start screen looked like.

### Getting around
- Back, Start and search along the bottom, as the capacitive keys were. Holding Start opens the shell's own commands: settings, hidden tiles, refresh app list, about.
- Swipe left from Start for the alphabetical app list, with the letter jump grid behind the section headers. Search from the list, and a query that matches nothing installed is handed on to the web.
- Swipe down at the top of Start pulls the notification shade down; push up at the bottom to land in app search.

### Look
- Twenty accent colours and the dark/light background, both live settings.
- A photo behind the tiles: 32 Lumia wallpapers are bundled, or pick your own, with optional blur and a slow drift that follows how the phone is being held.

### Apps, all written from scratch on the shell's own furniture
- **People** - the address book: everybody, their cards, and the editor that writes one. Read from and written back to the phone's own contacts, so nothing lives only inside the launcher.
- **Phone** - favourites, the call history and the keypad. Make it the phone's default dialler and it gets the in-call screen too - over the lock screen, with hold, audio routing and "can't talk now" replies - and reports its own missed calls.
- **Messaging** - the text conversations, drawn as the two columns of bubbles the phone had. Make it the default messaging app and every text on the device is delivered, written down and announced here.
- **Music** - Zune, laid out as the six-section panorama the phone had. Plays whatever MediaStore knows about, keeps playlists, and shows up as a browsable source in Android Auto.
- **Internet Explorer** - the phone's browser: the page gets the whole screen and everything else is on one dark strip at the bottom. Tabs restored between sessions, favourites, downloads, history. Can be made the phone's default browser so links open here.
- **Weather** - current conditions, the day, the week and other places, on one panorama. Fed by [Open-Meteo](https://open-meteo.com/); the Start tile, the app and the forecast panel all read the same fetch.
- **News** - the tile's stories opened out, a section per outlet. BBC, The Guardian, NPR, Al Jazeera, Deutsche Welle, Sky News, The Verge and Ars Technica, each one switchable in settings.
- **Alarms** - alarms, stopwatch and countdown on one panorama. Alarms survive a reboot and ring over the lock screen.
- **Files** - the plain file list WP8.1 finally got in 2014, with a select mode and a clipboard that survives closing the app.
- **Notepad** - notes and an archive as two sections of one panorama, with pictures from the camera or the gallery. The same notes the desktop launcher keeps, in the same place.
- **Calculator**, **Minesweeper** and **Solitaire** - the phone versions: no window, no chrome, the field or the keypad *is* the page.
- **Welcome** - what changed, fetched from the GitHub releases, and the nearest thing here to an about box.

### Keyboard
A full Windows Phone keyboard, and an input method for the whole phone rather than just for this app - turn it on in system settings and it comes up in every text box on the device.

- 22 layouts, Latin, Greek and Cyrillic. English ships with a word list, so it corrects and predicts out of the box; the other languages type perfectly well and simply make no suggestions yet.
- Suggestions and autocorrect from a trie speller, bigrams and the words it learns from you, with symbols on hold, an emoji panel and a clipboard.
- GIF search, which needs [your own GIPHY key](https://developers.giphy.com/dashboard/) pasted into the keyboard's settings - one key baked into a public repo would be one key answering for every install.
- Dictation that never leaves the phone, via Vosk: about 40 MB of model fetched on demand (Swedish is 303 MB and says so first), for the twelve languages Vosk publishes a small model for. Everything else falls back to the phone's own recogniser.

### Housekeeping
- Checks GitHub releases for a newer APK and offers to download it.
- New and removed apps are picked up as they are installed.

## Special Permissions
Most of what the launcher does needs nothing special. A few things do, and Android restricts them by default - especially for side-loaded apps:

- **Notification access** - the counts and lines on the tiles.
- **All files access** - the Files app.
- **Default phone / messaging app** - Phone's call screen, and Messaging's conversations. Offered as a prompt inside each of them; declining leaves the call history and the read-only side of your texts working, and leaves People a perfectly good address book either way.
- **Default browser** - links opening in Internet Explorer instead of leaving the launcher.

Notification access is the one Android hides behind Restricted Settings on a side-loaded build. Two ways around it:

### Option 1 - Install via ADB
Apps installed with adb install aren't treated as the "untrusted sideload" case, so Restricted Settings doesn't trigger.
Just: `adb install -r app-release.apk`
Then go to Settings → Notification access and you should be able to toggle the service without the "Restricted setting" dialog.

### Option 2 - Allow restricted settings
1. Settings → Apps → See all apps → Windows Phone
2. Tap the ⋮ three-dot menu (top right)
3. Tap "Allow restricted settings", unlock with PIN if asked
4. Now go to Notification access and enable the service.

## Building
Open the project in Android Studio and run it, or `./gradlew assembleDebug` from the command line. minSdk 29 (Android 10), targetSdk 36, Java 11. Nothing else is needed - there are no keys or services to configure, apart from the GIPHY one above if you want GIFs on the keyboard.

## Notes
1) Claude Code was used to create most of this as a fun side-project of mine. Do **NOT** expect super clean code or great organization, it was never the goal. Feel free to refactor things that need refactoring, and submit a PR if something is bothering you.
2) I claim **NO** copyright over any of the assets used in this project. Most of them belong to Microsoft, and there is no goal to do anything illegal with them. This is just a nostalgia project for all us old Windows fans. The code is GPL-3.0; see [LICENSE](LICENSE), and [NOTICE](NOTICE) for what the fonts, wallpapers, icons and word lists are and who they belong to.
3) This used to be MIT. It went GPL-3.0 when Cortana learned to name a song: the recogniser is a port of [SongRec](https://github.com/marin-m/SongRec), which is GPL, and Shazam's signature format is only written down inside it. That seemed a fair trade for work somebody else did first and published. [NOTICE](NOTICE) explains it in full.
