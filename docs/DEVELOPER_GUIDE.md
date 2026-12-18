# KSU Store — Developer Guide

## Architecture
KSU Store follows MVVM with constructor injection via `AppContainer`:
- `data/model/` — Immutable domain models, 14 `ModuleCategory` definitions, compatibility and download status enums.
- `data/security/SecurityUtils.kt` — URL validation, GitHub blob-to-raw conversion, private/metadata IP blocking, DNS rebinding protection (in `AppContainer`), SHA-256 hashing, safe ZIP structural checks (magic bytes, Zip-Slip path traversal check, entry/size limits), and text sanitization.
- `data/local/` — Room database (`KsuStoreDatabase`, entities, DAOs) and DataStore (`UserPreferencesRepository`).
- `data/remote/` — `RepositoryParser` (strict untrusted JSON parsing) and `RepositoryFetcher` (OkHttp with HTTPS redirect enforcement and 10 MB manifest cap).
- `data/download/ModuleDownloadManager.kt` — Streaming OkHttp ZIP downloader, progress throttling, cancellation, atomic `.part` rename, SHA-256 + ZIP validation, SAF copy, `FileProvider` share/manager handoff, and notifications.
- `data/compat/DeviceCompatibilityEngine.kt` — Non-root detection of Android version, SDK, ABIs, `/proc/version` kernel string, and KernelSU/Next manager packages via least-privilege `<queries>`.
- `ui/` — Jetpack Compose Material 3 Expressive UI, adaptive `NavigationBar` / `NavigationRail` scaffold (`KsuStoreAppRoot`), ViewModel (`KsuStoreViewModel`), and modular screens.

## Repository JSON Format
Required top-level fields:
- `name` (string)
- `modules` (array)

Optional top-level fields:
- `owner`, `description`

Required module fields:
- `id`, `name`, `download` (HTTPS URL)

Optional module fields:
- `developer` (`author`), `description`, `version`, `category`, `sha256` (64-char hex), `github` (`source`), `icon`, `screenshots` (string array), `android`, `min_sdk` (int), `architectures` (`arch`, string array), `kernelsu` (bool), `kernelsu_next` (bool), `changelog`, `dependencies` (string array), `install_instructions`, `removal_instructions`, `license`, `size` (bytes), `updated_at` (ISO-8601), `featured`, `popular`, `recommended`.

See `docs/example-repository.json` and `docs/example-module-manifest.json`.
