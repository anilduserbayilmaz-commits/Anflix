# ANFLIX for Windows — experimental portable build

ANFLIX Windows is a self-contained .NET 8 WinForms shell with Microsoft's WebView2 runtime and the same UI asset as the Android version.

- No Android emulator required.
- Unzip **the entire artifact** and run `ANFLIX.exe`; keep the `Assets` folder next to it.
- Requires the Microsoft Edge WebView2 Runtime on the Windows computer (usually present on Windows 11).
- Uses WebView2's HTML5 video capabilities, not Android Media3. Certain HLS/DASH/MKV streams and third-party network resources may not work.
- CloudStream's extension engine is **not** embedded. This app uses ANFLIX's own content discovery interface.
- Movies/series metadata does **not** imply the video can be streamed free of charge.
- This is a test/preview build; Windows installation and playback have not been tested on the user's PC.
