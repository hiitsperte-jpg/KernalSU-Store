# KSU Store

**Root customisation, made simple.**

KSU Store is a native Android application (Kotlin, Jetpack Compose, Material 3 Expressive) for discovering, verifying, and downloading KernelSU and KernelSU Next modules directly from serverless GitHub-hosted or HTTPS JSON repositories.

## Features Status (Honest Summary)

### Implemented
- Native Android app with ARM64 (`arm64-v8a`) support and responsive Phone (`NavigationBar`) + Tablet (`NavigationRail`) layouts.
- Material 3 Expressive Google Pixel-inspired design with dynamic wallpaper colours, Light / Dark / System theme, edge-to-edge layout, bundled `Plus Jakarta Sans` & `JetBrains Mono` fonts, and shimmer loading skeletons.
- All 6 main sections: **Home**, **Explore**, **Categories** (all 14 requested categories), **Installed** (manually tracked), **Downloads**, and **Settings**.
- Serverless repository engine: add/remove/enable/disable/refresh GitHub raw and HTTPS JSON repositories, automatic `github.com/blob/` to `raw.githubusercontent.com` conversion, duplicate module ID detection, last-refreshed timestamps, trust badges, and honest network/HTTP/rate-limit/JSON error reporting.
- Real OkHttp streaming ZIP downloads with live progress, cancellation, retry, file size display, SHA-256 checksum verification, and ZIP structural integrity + Zip-Slip/zip-bomb safety validation.
- Safe Android integration: `FileProvider` handoff to KernelSU / KernelSU Next Manager, Android Share Sheet, SAF custom download folder picker, `PackageManager` detection (`<queries>`), and `POST_NOTIFICATIONS` runtime alerts.
- Honest device compatibility engine comparing detected Android version, SDK level, ABI, kernel version, and KernelSU / KernelSU Next Manager packages against repository metadata.
- Local persistence via **Room** (repositories, cached modules, download history, favourites, recently viewed, manually tracked installed modules) and **DataStore** (theme, dynamic colors, auto-refresh, notifications, download location).
- Companion serverless HTML/CSS/JS website in `/companion-web/` with Web Crypto SHA-256 verification.
- Example repository & module manifests in `/docs/`.

### Partially Implemented
- **Optional SAF folder export:** Verified downloads are saved in app-scoped external storage (`Downloads`) and copied to the user-selected SAF folder when configured.
- **Root Manager Detection:** Detects KernelSU (`me.weishu.kernelsu`) and KernelSU Next (`com.rifsxd.ksunext` / `org.kernelsu.next`) packages via `PackageManager` only if visible to the app.

### Unavailable (By Design / Android Security Model)
- **Automatic flashing / silent installation:** Intentionally omitted. KSU Store never flashes modules or executes scripts.
- **Direct reading of installed KernelSU modules & conflict detection:** Unavailable without a verified privileged/root manager API. Installed entries are explicitly labelled **Manually tracked**.
- **Linux ARM64 desktop companion:** Not built in this Android repository; the serverless web companion in `/companion-web/` can be opened locally or hosted statically on ARM64 Linux desktops.

## Installation Guide
1. Build or download the APK (see `docs/BUILD_INSTRUCTIONS.md`).
2. Install on an Android device (API 24+, `arm64-v8a` recommended).
3. Open **KSU Store**, tap **Add Repo**, and paste an HTTPS GitHub raw JSON repository URL matching `docs/example-repository.json`.
4. Download a module ZIP, confirm **SHA-256 Verified** and valid ZIP status, then tap **Open Manager** to inspect/install manually inside KernelSU or KernelSU Next Manager.
