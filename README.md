# Stream Shelf

**Share a folder from Android or Windows.** Browse files and stream media on another device over your local network. Use the Android Receiver or a web browser to watch.

[**Website and downloads**](https://pranawkhandelwal.github.io/stream-shelf/) · [**Find Host**](https://shelfhost.netlify.app/) · [Releases](https://github.com/PranawKhandelwal/stream-shelf/releases) · [Checksums](SHA256SUMS)

Stream Shelf is an independent adaptation of **[Simple HTTP Server (SHTTPS)](https://github.com/truefedex/shttps) by Fedir Tsapana (@truefedex)**. The original server modules and file manager make this project possible. This project is maintained separately by [PranawKhandelwal](https://github.com/PranawKhandelwal).

## Choose your device

| Device | Download | Use |
| --- | --- | --- |
| Android phone or tablet with the files | [Host 5.0.8 APK](https://github.com/PranawKhandelwal/stream-shelf/releases/download/v5.0.8/StreamShelfHost-5.0.8.apk) | Android 8+, ARMv7 or ARM64 |
| Second Android device | [Receiver 5.0.1 APK](https://github.com/PranawKhandelwal/stream-shelf/releases/download/v5.0.8/StreamShelfReceiver-5.0.1.apk) | Android 6+, ARMv7 or ARM64 |
| Windows PC with the files | [Windows Host 1.0 EXE](https://github.com/PranawKhandelwal/stream-shelf/releases/download/windows-v1.0.0/StreamShelfHost-Windows.exe) · [Setup](#share-from-windows) | Windows 10 or 11, x64 |
| PC, Mac or Chromebook for viewing | [Open the web finder](https://shelfhost.netlify.app/) | Browser only |

The Android APKs are independently signed. Host 5.0.8 fixes repeated editor sign-in cooldowns and includes local Host discovery. Device compatibility and end-to-end browser discovery have not been verified on physical devices for this release.

Download the appropriate APK, compare its SHA-256 with [SHA256SUMS](SHA256SUMS), then open it on Android. If needed, allow installation for the app opening the APK and turn that permission off afterwards. On Windows, use `Get-FileHash .\StreamShelfHost-5.0.8.apk -Algorithm SHA256`.

## Screenshots

The Host file browser in grid and list modes, captured in Chrome with sample filenames. Select an image to view it at full size.

| Shared folders and media | Filtered documents |
| --- | --- |
| [![Folder grid](docs/library.png)](docs/library.png) | [![Document list](docs/documents.png)](docs/documents.png) |

## Share from Windows

[Download Windows Host 1.0](https://github.com/PranawKhandelwal/stream-shelf/releases/download/windows-v1.0.0/StreamShelfHost-Windows.exe) · [Windows source ZIP](https://github.com/PranawKhandelwal/stream-shelf/releases/download/windows-v1.0.0/StreamShelfHost-Windows-source.zip) · [Release notes](https://github.com/PranawKhandelwal/stream-shelf/releases/tag/windows-v1.0.0)

Windows Host is a portable, unsigned application for **Windows 10 and 11 x64**. It runs without an installer or background service. This release was compiled but has not been runtime-tested on Windows.

1. Download the EXE. In PowerShell, open the folder containing it and run `Get-FileHash .\StreamShelfHost-Windows.exe -Algorithm SHA256`. Compare the result with the Windows EXE entry in [SHA256SUMS](SHA256SUMS).
2. Open **StreamShelfHost-Windows.exe** and click **Choose folder**. Choose a dedicated local folder containing only the files you intend to share.
3. Select the Wi-Fi, Ethernet or hotspot adapter connected to your other device. Choose **Refresh** if the network changed. Leave the port at **8080** for automatic discovery.
4. Click **Start sharing**. If Windows Firewall prompts you, allow access only on a trusted private network.
5. On another device, scan the QR code, open the displayed address in a browser, or select the PC in Android Receiver. Use **Copy address** to share the link. **Open in browser** opens the library on the PC.
6. Click **Stop sharing** or close the window when finished.

### Windows features and limits

- **File browser and playback** — search, filter and sort files, switch between grid and list views, copy links, download files and seek through supported videos.
- **Optional uploads** — enable uploads before starting the share. New files can be added without a password. Existing names are refused. Choose a drive with hard-link support, such as NTFS.
- **Session activity** — view client and request counts, bytes sent and received, and errors. Counters reset with each new share.
- **Local access** — anyone on the selected subnet can read shared files over unencrypted HTTP. Leave uploads off unless needed. Avoid public networks and never run unexpected uploads.
- **Discovery** — the [web finder](https://shelfhost.netlify.app/) can identify a PC serving at `streamshelf.local:8080`. Windows Host 1.0 advertises itself without providing an Android-style directory of nearby Hosts. If names conflict or multicast is blocked, use the displayed IP address or QR code.

To build Windows Host, extract the [Windows source ZIP](https://github.com/PranawKhandelwal/stream-shelf/releases/download/windows-v1.0.0/StreamShelfHost-Windows-source.zip) and follow its **README.txt**. It contains the Go source, embedded browser, build instructions and third-party licenses. GitHub’s automatic source archives for the release contain the Android repository.

## Share a folder from Android

1. Connect both devices to the same Wi-Fi, or enable a hotspot on one and join it from the other.
2. Open **Host**. Choose a folder and grant access. Start with a small media folder. Whole internal storage sharing exposes all files Android allows the app to read.
3. Choose the Wi-Fi or hotspot interface when more than one appears. Leave port **8080** for the simplest setup.
4. Tap **Start sharing**. Keep the displayed address handy. The QR button can open it on another device.
5. Use one of the connection methods below. Stop sharing when finished.

### On Android

Open Receiver and use discovery on the matching HTTP port. Select a Host, open a folder and tap a file. The Android viewer uses LibVLC for playback. Double-tap the left or right side to skip ten seconds, swipe vertically for brightness or volume, and use playback controls for speed and subtitles. Choose an external app when preferred. Android 8+ can share a temporary read-only stream with compatible apps. Keep Receiver running during playback.

### On a computer

Open **[shelfhost.netlify.app](https://shelfhost.netlify.app/)** and allow local network access if prompted. No button is required to start discovery. Select **Open** beside a Host to browse it. The list refreshes every 25 seconds while the page is visible. You can also refresh immediately.

For automatic discovery, start an HTTP Host 5.0.7 or later on port **8080** first. The browser needs to resolve **http://streamshelf.local:8080/**. That Host uses multicast DNS to collect other Stream Shelf HTTP services on its network, including other ports. The finder requests the local directory at /.well-known/stream-shelf?peers=1. It shows the responding Host and the advertised names and ports reported by that device. Advertisements may be stale. Only the responding Host is confirmed reachable. The website does not send the list or your shared files to Netlify.

A Host 5.0.6 at the default address can only identify itself. The directory requires 5.0.7 or later. If your browser blocks local access, multicast is unavailable, or the default address cannot be reached, use the Host QR code, QR image, or direct address options. For HTTPS or original SHTTPS, use a direct connection. QR images are decoded in the browser.

## What changed from upstream

| Area | Stream Shelf additions |
| --- | --- |
| Android Host | Tablet layout, network selection, QR sharing, storage selection, profiles and sharing controls |
| Receiver | Companion Android app for discovery, browsing, streaming, previews and app handoff |
| Media | LibVLC playback, subtitle options, seeking, resume controls and browser previews |
| Web library | Server-rendered file cards and direct links, category filters, sorting, search, list/grid views, thumbnails and uploads |
| File manager | Separate access to the adapted SHTTPS interface for bulk operations, directory drops, ZIP downloads and editing |
| Server | Changes to range reads, bulk writes, directory lookup, guest uploads and access handling |
| Analytics | Host overview, clients, files, history, HTTP errors and CSV export |
| PC finder | Static site, local mDNS advertisement and dedicated discovery response |

The original SHTTPS code supplies the HTTP server, Android storage integration, WebDAV, authentication and file-management foundations. See the [upstream revision](https://github.com/truefedex/shttps/tree/9a683591fe5b74a6f5a9e5540399b42bdeaf50f5) and [modified modules](shttps).

## Android access and privacy

- Use a trusted LAN. Allowed clients can browse and stream without signing in. An editor login does **not** make shared files private.
- Enable **Allow uploads** only for a writable folder. Guests can create new files without a password. Use editor credentials to modify existing files. Restrict allowed client addresses when necessary.
- HTTP is unencrypted. Avoid public Wi-Fi, port forwarding and internet exposure. HTTPS requires your own certificate and a direct browser connection.
- Host Analytics keeps session information including filenames and client addresses. The history view retains up to 30 normally ended session summaries. Treat CSV exports as sensitive. HTTP errors include authentication challenges.
- Playback depends on device codecs. Browser text previews are capped at 512 KiB and archive previews at 32 MiB. Office previews extract text. These limits do not cap video streaming.

## Troubleshooting

| Problem | What to check |
| --- | --- |
| Finder cannot confirm Host | Allow local network access, check the port and try the displayed IP. Check guest isolation, VPN routing and hotspot client restrictions. |
| Browser page is incomplete | Use **Basic view** or append `?plain=1` to the folder address. Check storage access and the folder listing setting. |
| Editor sign-in paused | Wait for the displayed retry interval. If your browser has saved an outdated editor password, update it before retrying. Host 5.0.8 isolates cooldowns by client IP and keeps guest file access available. |
| Upload refused | Check write permission, available space and duplicate names. Drop whole directories in File manager. |
| Video cannot play | Try Receiver, an external player or Copy link. Browser codec support varies. |
| Incorrect version ordering | [Historical APKs and sources](https://github.com/PranawKhandelwal/stream-shelf/releases/tag/archive-5) include early 5.1 and 5.2 experiments. They predate the rollback. Host 5.0.8 has Android version code 18. |

## Build and relink the Android apps

Use Windows PowerShell 7, JDK 17, Android SDK platform 35 and Android build tools 35. Place the unpacked JDK in a `jdk-*` subdirectory, platform files in `android-35` and build tools in `android-15`. The latter is the directory name expected by the scripts. Install Node.js to rebuild web assets.

```powershell
node bundle.cjs
./prepare5.ps1
```

The script fetches dependencies, builds the modified modules, creates a local signing key and produces `StreamShelfHost-5.apk` and `StreamShelf-5.apk`. Keep your own key and password file private. Locally signed builds cannot update a package signed with a different key. To relink, replace the modules under `shttps/` or supply a compatible `vlc.aar` before a clean build.

- Android entry points are [Host.java](Host.java) and [Main.java](Main.java). [Analytics.java](Analytics.java) implements the dashboard.
- [library-shell.html](library-shell.html) and [library.js](library.js) implement the local browser. [bundle.cjs](bundle.cjs) assembles the library and file manager.
- [docs](docs) contains the public static site served by GitHub Pages. The standalone finder is hosted separately on Netlify. Changing the finder origin also requires updating the allowed origin on the marker response in FilesRequestHandler.java.

## Credits and license

- **Fedir Tsapana** © 2024, [SHTTPS](https://github.com/truefedex/shttps), [LGPL 2.1 or later](shttps/LICENSE). Original notices are preserved. Stream Shelf modifications and additions are available under the [same license](LICENSE). Third-party components retain their own licenses.
- **VideoLAN and VLC contributors**, LibVLC Android 3.7.8. [Credits and source revisions](baseassets/credits.txt), [bindings source](baseassets/libvlc-sources.jar), [LGPL](baseassets/lgpl.txt), [VLC source](https://code.videolan.org/videolan/vlc/-/tree/9a9dea46d6) and [JNI source](https://code.videolan.org/videolan/libvlcjni/-/tree/0c32e70).
- **ZXing authors**, QR codes, [Apache 2.0](assets/zxing.txt). **Android Open Source Project**, AndroidX, and **JetBrains**, Kotlin runtime, [Apache 2.0](baseassets/apache.txt).
- **JmDNS contributors**, [JmDNS 3.6.1](https://github.com/jmdns/jmdns), [Apache 2.0](baseassets/apache.txt). **QOS.ch**, SLF4J 2.0.7, [MIT](assets/slf4j-license.txt).
- **Arjun Barrett**, fflate, [MIT](assets/shttps-static-public/fflate-license.txt). **Paul S. Hawke, Jarno Elonen and Konstantinos Togias**, [NanoHTTPD notice](assets/nano-license.txt).


