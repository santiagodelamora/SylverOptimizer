# AGENTS.md

Instructions for AI coding agents working on SylverOptimizer. People should start with [`CONTRIBUTING.md`](./CONTRIBUTING.md); this file sums up what an agent needs to keep working on the project, plus the rules that are easy to break by accident.

## What the project is

SylverOptimizer is a RAM and CPU monitor with a temporary-file cleaner. It ships as two separate native apps that share no code but must offer the same features and look:

- `windows/`: Windows 10/11 desktop app in C# / WPF / .NET 10 (`net10.0-windows`). It can run as Administrator.
- `android/`: Android 8.0+ app (minSdk 26, targetSdk 35) in Kotlin / Jetpack Compose.

The user-facing description of every feature is in [`README.md`](./README.md) and [`MANUAL_DE_USUARIO.md`](./MANUAL_DE_USUARIO.md). Read them before you change how a feature behaves.

## Repository map

- `VERSION`: the only place the version number lives. The csproj, `build.gradle.kts`, `Crear_Instalador.bat` and the release workflow read it.
- `windows/`
  - `Services/`: Windows services and their interfaces (`ServiceContracts.cs`). `NativeMethods.cs` holds every P/Invoke signature.
  - `ViewModels/DashboardViewModel.cs`: dashboard state and logic, with no WPF dependency.
  - `MainWindow.xaml` / `.xaml.cs` and `Views/` (`DashboardView`, `SettingsView`): only show the ViewModel state and apply the color themes (`Resources/Styles.xaml` holds the default brushes and shared styles merged in `App.xaml`).
  - `App.xaml.cs`: single instance (`SingleInstanceGuard`) and global error handling (`ErrorLog`, writes `%LocalAppData%\SylverOptimizer\errors.log`).
  - `Resources/Strings.resx` (Spanish, default) and `Strings.en.resx` (English): UI texts. The typed `Strings` class is generated into `obj\` at build time. Do not add a `Strings.Designer.cs`.
  - `Installer/SylverOptimizer.iss`: Inno Setup 6 installer, in English and Spanish.
  - `SylverOptimizer.Tests/`: xUnit tests.
- `android/app/src/main/java/com/sylveroptimizer/android/`
  - `services/`: Android services and their interfaces (`ServiceContracts.kt`).
  - `ui/SylverOptimizerViewModel.kt`: state and logic. It gets its texts through `UiStrings`, so it needs no `Context`.
  - `ui/SylverOptimizerScreen.kt`, `ui/DashboardSection.kt`, `ui/SettingsSection.kt`, `ui/TelemetryWidgets.kt`: Compose UI.
- `android/app/src/main/res/values/strings.xml` (Spanish, default) and `values-en/strings.xml` (English): UI texts.
- `android/app/src/test/`: JUnit tests.
- `.github/workflows/ci.yml`: builds and tests both apps on every push and Pull Request to `desarrollo` and `estable`.
- `.github/workflows/release.yml`: publishes the installers when a `vX.Y.Z` tag is pushed.

## Build and test

Run the tests of every platform you touched before you say a change is done. CI runs the same commands.

Windows (needs Windows and the .NET 10 SDK):

```powershell
cd windows
dotnet build SylverOptimizer.csproj --configuration Release
dotnet test SylverOptimizer.Tests/SylverOptimizer.Tests.csproj --configuration Release
```

Android (JDK 17+ and Android SDK 35; the Gradle wrapper downloads Gradle):

```powershell
cd android
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
```

On macOS or Linux use `./gradlew`. Without the production keystore, `assembleRelease` produces an unsigned APK. That is expected: the build still validates R8.

## Architecture

Both apps follow the same pattern. Keep it when you add features:

- Services that call the operating system sit behind interfaces (`ISettingsStore`, `ISystemMonitor`, `IRamOptimizer` on Windows; `SettingsStore`, `SystemMonitor`, `RamOptimizer` on Android).
- The ViewModel holds all state and logic and depends only on those interfaces. Its tests use in-memory fakes.
- The window or screen only displays the ViewModel state. Put new logic in the ViewModel or a service, not in `MainWindow.xaml.cs` or a composable.
- The auto-optimization rules (`AutoOptimizePolicy`) are a separate class on each platform, with their own tests.

## Rules

### Honest numbers

The app must never show invented figures. This is the main lesson of the project's history.

- Report only measured values: freed RAM is the difference in available memory measured before and after.
- If something cannot be measured, show `N/D` (Spanish) or `N/A` (English). Do not estimate it.
- Do not claim that an action had an effect the code cannot confirm, such as how many apps were closed.
- On Android, the CPU gauge is the average core frequency against its maximum, not CPU usage: apps cannot read real CPU usage since Android 8.

### Platform limits

- Android 14+ does not let an app close other apps' processes. `OptimizerService.canCloseOtherApps` gates those features. Hide them on Android 14+; do not show buttons that do nothing.
- Android only lets the app clear its own cache. For phone storage, the app links to the system storage manager.

### Safety of the Windows cleaner

The Windows app can run as Administrator and deletes files, so a bug here can delete files outside the temp folders. When you touch `OptimizerService.cs` or `NativeMethods.cs`:

- Keep skipping junctions, symlinks and other reparse points.
- Keep deleting by handle, opened without following reparse points, and only when the real path is inside the root folder.
- Keep deleting only files older than `MinCleanupAge` (7 days).
- Do not add `C:\Windows\Prefetch` or other system folders.
- Add or update tests in `CacheCleanerTests.cs`.

See [`SECURITY.md`](./SECURITY.md) for what counts as a vulnerability.

### Native code and threads (Windows)

- Declare every new P/Invoke in `windows/Services/NativeMethods.cs`.
- Handle access-denied and privilege errors without crashing.
- Keep slow work off the WPF UI thread.

### UI text and languages

- Never hard-code visible text in C#, XAML or Kotlin. This includes banner and activity log messages.
- Add every new text with the same key and the same placeholders to both language files: `Strings.resx` and `Strings.en.resx` on Windows, `values/strings.xml` and `values-en/strings.xml` on Android.
- Usage: `Strings.MyKey` in C#, `{x:Static res:Strings.MyKey}` in XAML, `stringResource(R.string.my_key)` or `formattedStringResource(...)` in Compose, `UiStrings` in the Android ViewModel.
- On Android, use positional placeholders (`%1$s`, `%2$d`) when a text has more than one value. Numbers use `Locale.US` (decimal point) in both languages.
- `LocalizationTests` (Windows) and `StringResourcesTest` (Android) fail if a key or placeholder is missing in one language.
- Spanish is the default language. English is used when the system language is English.
- Theme ids saved in `settings.json` and `SharedPreferences` are never translated.

### Color themes

Both apps have the same 8 color themes, defined in `AppSettingsService.cs` and `AppSettingsService.kt`. New UI elements must use the theme resources so they work in all 8, including the light ones (*Modo Claro Cristal* / *Crystal Light Mode* and *Gris Claro* / *Light Gray*).

### Feature parity

A user-facing change on one platform usually needs the same change on the other one. If it does not apply there (for example, a Windows-only API), say so in your summary.

### Code style and language

- Follow [`.editorconfig`](./.editorconfig): UTF-8, 4 spaces (2 in YAML, JSON and Markdown), file-scoped namespaces and braces in C#.
- Write code, identifiers and new comments in English. Many existing comments are in Spanish: you may translate the ones in the code you change. Do not delete or shorten existing comments you were not asked to change.
- Explain the "why" in comments, as the existing code does.

### Documentation

When a change is visible to users, update the docs in both languages: `README.md` and `MANUAL_DE_USUARIO.md` (Spanish), `README.en.md` and `USER_MANUAL.en.md` (English). The English docs name buttons as the English UI shows them.

## Git workflow

- `desarrollo` is the integration branch. `estable` holds released versions: never commit to it or open Pull Requests against it.
- Work on `desarrollo` or on a branch made from it: `feat/...`, `fix/...`, `refactor/...`, `docs/...`.
- Do not commit, push, tag or open Pull Requests unless the person you work for asks. When you finish a change, give them a drafted commit message in the format below.

Commit messages use Conventional Commits, with the summary and the explanation in English and Spanish, then one bullet per changed file:

```text
<type>(<scope>): <English summary> / <Spanish summary>

EN: <What changed and why, in English.>

ES: <Qué cambió y por qué, en español.>

- <path>: <what changed in that file>
- <path>: <what changed in that file>
```

- Types: `feat`, `fix`, `perf`, `refactor`, `test`, `docs`, `style`, `build`, `ci`, `chore`.
- Scope: `windows` or `android`. Leave it out when the change affects both platforms or neither.
- `git log` has many examples.

## Versions and releases

- To change the version, edit only `VERSION` (`MAJOR.MINOR.PATCH`). Minor and patch must be below 100, because the Android `versionCode` is built from them (`1.2.3` becomes `10203`).
- A release is published when a maintainer pushes an annotated tag `vX.Y.Z` on `estable` that matches `VERSION`. The workflow fails if they differ, and it needs the four `ANDROID_*` signing secrets. The full steps are in section 7 of [`CONTRIBUTING.md`](./CONTRIBUTING.md).
- Agents never create release tags.
- Never commit keystores (`*.jks`, `*.keystore`), passwords or signing secrets.

## Local files

`MEJORAS.md`, at the repository root, is the maintainer's local list of improvements. It is in `.gitignore`, so a fresh clone does not have it. If it exists, work through its unticked items in order, one at a time, and tick `[x]` in its index when an item is done.
