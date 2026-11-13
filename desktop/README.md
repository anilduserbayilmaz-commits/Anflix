# ANFLIX Windows Technical Preview (V1.2)
This is a standalone Windows desktop shell around ANFLIX's shared HTML catalog and movie discovery interface. It uses Microsoft Edge WebView2 Runtime; no Android emulator is required. It is **not** CloudStream's native Windows app and does **not** support CloudStream extensions.

## Build
Run `dotnet publish desktop/ANFLIX.Desktop.csproj -c Release -r win-x64 --self-contained true` on Windows. The GitHub Actions Windows workflow publishes a ZIP with ANFLIX.exe and required assets.

## Scope
Windows catalog, search, open-license media discovery, browser-based playback. Android V1.2 includes a separate native Media3 player for compatible HTTPS MP4/HLS/DASH sources. Streaming reliability remains provider-dependent. DRM/subscription bypass and unpaid access to commercial movie catalogs are not included.
