# Stream Shelf Host 5.0.4 and Receiver 5.0.1

The Android host and media interface use SHTTPS by Fedir Tsapana, revision 9a683591fe5b74a6f5a9e5540399b42bdeaf50f5. This build modifies the original modules for bounded range reads, bulk writes, single-pass directory browsing and early exit during folder lookup. The three server modules are supplied under LGPL 2.1 or later. The browser template is adapted from the same project. See shttps/LICENSE and assets/lgpl.txt. ZXing is used for QR codes. See assets/zxing.txt. Stream Shelf-specific Java and browser additions in this bundle may be used and modified under LGPL 2.1 or later.

## Rebuild or relink

On Windows with PowerShell 7, unpack a JDK 17 in a jdk-* subdirectory here. Place Android platform 35 in android-35 and Android build tools 35 in android-15 (the folder name from the SDK archive). Run ./prepare5.ps1. This fetches the compile dependencies from Maven Central and Google, generates a separate local signing key and builds the app. Preserve your own signing key and pass file for subsequent builds. A locally signed APK cannot replace an APK signed by a different key in place.

Edit or replace the modules in shttps before building. The core.ps1 script builds core.jar from the module sources. The build5.ps1 commands link the host and package assets. The result is StreamShelfHost-5.apk and StreamShelf-5.apk in this directory. The installed server reads the bundled browser directly from assets. The new interface is in file-browser.html, shttps-static-public/shelf.js and shttps-static-public/shelf.css.

## Usage

Choose one folder or internal storage. Start sharing on trusted Wi-Fi and open the displayed address. File manager opens the underlying SHTTPS controls. Stop sharing to change settings. New files can be uploaded without signing in when Allow uploads is on. Optional editor credentials are for modifying existing files. Grant write permission by choosing the folder again if needed. Profiles do not save passwords. HTTPS requires your own PKCS#12 key and certificate with matching passwords. HTTP does not encrypt logins or files. HTTPS shares should be opened in a browser. The Android player has not been updated for authentication or HTTPS discovery.



## Playback and previews

Both apps include the same native viewer. Tap a supported file in the receiver or use Open local file on either device. Tap the video to show controls. Double-tap a side for a 10-second skip, swipe sideways to seek, and swipe vertically on the left or right for brightness or volume. Swipe the bottom controls horizontally for additional options. A matching SRT, VTT or ASS file in the receiver folder can be selected automatically. You can also load a subtitle from the device. The external app chooser is available from the title bar or the receiver file menu. On Android 8 or newer it grants a read-only content URI backed by the host's byte range endpoint while the receiver process is running. Older versions send a stream URL to compatible apps. No external player is pinned.

VideoLAN LibVLC 3.7.8 is included as unmodified dynamically loaded ARMv7 and ARM64 shared libraries. See baseassets/credits.txt, baseassets/lgpl.txt and the bundled bindings source. To relink, place an API-compatible replacement vlc.aar in this directory before running prepare5.ps1. Bundled fflate 0.8.2 is MIT licensed, see assets/shttps-static-public/fflate-license.txt.

Browser playback uses built-in browser codecs. Native Office previews extract text, without preserving page layout or formulas. Archives show entry names. Text previews are limited to 512 KiB and local previews of images, archives and documents to 64 MiB. Browser archive previews are capped at 32 MiB. Media streams are independent of these preview limits. The browser can request an Android app handoff but cannot force the Android chooser or override browser link handling.


## Wi-Fi and hotspot build

This branch starts from v5.0 with hotspot support. Host now has Android version code 14 and Receiver retains version code 11. Install over the existing Stream Shelf packages using the supplied APKs.

Turn on the hotspot on either tablet, then connect the other device to it. In Host, use the Network menu if Wi-Fi and hotspot are both available. Sharing is restricted to the chosen interface. If it disappears, start sharing again on the new interface. The receiver checks private IPv4 Wi-Fi addresses and hotspot interfaces visible to Android. It tries the gateway and scans the local /24 or narrower subnetwork at the selected HTTP port. Configurations with isolated clients, hidden interfaces or restricted LAN access may block discovery. For HTTPS use the browser address or QR code.

Under Settings, enable Allow uploads and select writable storage. Clients can send new files from the browser or the Android receiver without a login. Other allowed clients can also send files, so use a trusted network and restrict the folder if necessary. Existing names are refused for guest uploads. To manage existing files using an account, set the optional editor login and use Editor sign-in in the browser. The receiver uses Android's document picker to stream the selected file to Host.


## Host 5.0.4

The local Host Analytics page has Overview, Clients, Files, History and Errors views. History retains summaries for the last 30 normally stopped sessions. IP addresses and filenames are held in memory for the session. Export CSV gives summary data, chart samples and HTTP error categories. The HTTP error count includes all 4xx and 5xx responses, including authentication challenges.

The browser interface loads scripts, styles and the initial listing together. For a simple HTML folder listing, use ?plain=1 on the current folder URL. The compiled template is assets/file-browser.html. Run node bundle.cjs after editing browser-shell.html or any bundled CSS or JavaScript source under assets/shttps-static-public. Rebuild with prepare5.ps1. Browser changes, traffic monitoring and the Host dashboard are independent of the unchanged receiver.

## Library in Host 5.0.4

The main browser is built from library-shell.html and library.js. Run node bundle.cjs to regenerate assets/library.html and assets/file-browser.html. The Host generates linked file cards for each directory. The media helpers and archive reader are bundled locally. File manager opens the advanced SHTTPS interface at ?manager=1&forceContents=1. Use that page for directory drops, ZIP downloads and editing. The basic view remains available at ?plain=1.
