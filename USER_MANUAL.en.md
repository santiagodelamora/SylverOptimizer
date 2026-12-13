# 📖 User Manual — SylverOptimizer (Windows & Android)

> 🌐 **Language / Idioma:** [🇪🇸 Español](./MANUAL_DE_USUARIO.md) | **🇺🇸 English**

Welcome to the official user manual for **SylverOptimizer**, a native suite for real-time hardware monitoring, RAM freeing and temporary file cleanup built for **Windows 10 / 11 (x64)** and **Android 8.0+**.

---

## 📑 Table of Contents

1. [Introduction & System Safety](#1-introduction--system-safety)
2. [Installation & Execution Modes (Windows & Android)](#2-installation--execution-modes-windows--android)
3. [Global Header Bar & Navigation](#3-global-header-bar--navigation)
4. [System Health Banner & 1-Click Optimization](#4-system-health-banner--1-click-optimization)
5. [Physical RAM & Cache Module](#5-physical-ram--cache-module)
6. [Processor (CPU / SoC) & Cache Module](#6-processor-cpu--soc--cache-module)
7. [Processes Panel (Windows) & Recently Used Apps (Android)](#7-processes-panel-windows--recently-used-apps-android)
8. [Optimization & Activity Log](#8-optimization--activity-log)
9. [Settings Section & Color Themes](#9-settings-section--color-themes)
10. [Frequently Asked Questions & Usage Tips (FAQ)](#10-frequently-asked-questions--usage-tips-faq)

---

## 1. Introduction & System Safety

**SylverOptimizer** shows the memory and processor usage of your PC or mobile device at all times, frees memory from other processes where the operating system allows it, and cleans old temporary files.

### Before you start: what to expect
Windows and Android already manage memory on their own. "Cached" or "standby" memory counts as available and is reused as soon as an app needs it, so freeing it rarely makes a device faster. SylverOptimizer shows **real measurements**: if an action frees no measurable memory, it says so; if something cannot be measured, it shows `N/A`.

### Interface language
SylverOptimizer follows the system language: it is shown in **English** when Windows or Android is set to English, and in **Spanish** for Spanish or any other language. This manual names the buttons as they appear in English; the [Spanish manual](./MANUAL_DE_USUARIO.md) names them as they appear in Spanish.

### How does it work without putting your device at risk?
SylverOptimizer uses only the official APIs of each operating system:

- **🖥️ On Windows (`Win32` & `NT Native API`):**
  - **`EmptyWorkingSet` (`psapi.dll`)**: asks Windows to trim a process's memory pages. It does not close applications or delete data; the pages are loaded again when the program needs them. As Administrator, the app uses a single kernel call that trims every process.
  - **`NtSetSystemInformation` (`ntdll.dll`)**: empties the *Standby List* and the *Modified Page List*. Only with Administrator rights and only when you ask for it.
  - **Safe temporary file cleanup**: deletes only files older than 7 days, keeps files in use and read-only files, never follows junctions or symlinks, and does not touch `C:\Windows\Prefetch`.

- **📱 On Android (`ActivityManager`, `UsageStatsManager` & `/proc`):**
  - **`ActivityManager.killBackgroundProcesses`**: on Android 13 and below, asks the system to close background processes. Since Android 14 the system does not let an app close other apps' processes, so those features are hidden.
  - **Root-free telemetry (`/proc/meminfo` & `sysfs`)**: reads memory (*Cached*, *Buffers*, *Swap / ZRAM*) and the processor core frequencies.

---

## 2. Installation & Execution Modes (Windows & Android)

### 🖥️ On Windows 10 / 11 (x64)
1. **Installer**: download `SylverOptimizer_Setup.exe` (latest version) from *GitHub Releases* to install the app with Start Menu and Desktop shortcuts.
2. **Portable mode (no install)**: after running `windows/Crear_Instalador.bat`, the self-contained executable is at `windows/publish/SylverOptimizer.exe` (it bundles the `.NET 10` runtime).
3. **Developer quick launch**: double-click `windows/Ejecutar_SylverOptimizer.bat`.

The app opens only once per session: running it again brings the already open window to the front.

| Windows Feature | Standard User | Administrator (`🛡️`) |
| :--- | :---: | :---: |
| Real-time monitoring of RAM, CPU, processes, threads and handles | ✅ Yes | ✅ Yes |
| RAM freeing (`Working Sets`) of the user's processes | ✅ Yes | ✅ Yes (every process, via kernel) |
| Cleanup of `%TEMP%` and the thumbnail cache (files older than 7 days) | ✅ Yes | ✅ Yes |
| DNS cache flush (`ipconfig /flushdns`) | ✅ Yes | ✅ Yes |
| Cleanup of `C:\Windows\Temp` (files older than 7 days) | ❌ No access | ✅ Yes |
| Kernel *Standby List* purge (not recommended) | ❌ Requires Admin | ✅ Yes |

### 📱 On Android 8.0 or Higher
1. **Direct installation (APK)**: download `SylverOptimizer_Android.apk` (latest version) from *GitHub Releases* on your phone or tablet and open it to install (allow installation from your browser or file manager the first time).
2. **From Android Studio**: open the `android/` folder in Android Studio and press **Run (`▶`)** on a physical device or emulator.

| Android Feature | Android 8 to 13 | Android 14 or higher |
| :--- | :---: | :---: |
| Monitoring of RAM, Kernel Cache, Swap / ZRAM and battery temperature | ✅ Yes | ✅ Yes |
| Average CPU frequency (`N/A` if the device blocks `sysfs`) | ✅ Yes | ✅ Yes |
| Free RAM, purge cached apps and Auto-RAM | ✅ Yes | ❌ Not allowed by the system |
| Close a specific app | ✅ `Release` button | ✅ `Settings` button (force-stop manually) |
| Recently used apps list | ✅ With *Usage Access* | ✅ With *Usage Access* |
| SylverOptimizer cache cleanup and storage manager shortcut | ✅ Yes | ✅ Yes |

> **💡 Tip:** to see the recently used apps list, tap the **`🛡️ Usage Access`** button in the top-right corner and authorize **SylverOptimizer** on the system screen that opens.

---

## 3. Global Header Bar & Navigation

At the top of the screen you will find the global controls:

1. **App title**: gradient `⚡` icon and the **SylverOptimizer** name.
2. **View selector (`📊 Dashboard` | `⚙️ Settings`)**: switches between the monitoring dashboard and the customization panel.
3. **Quick toggle `Auto-release RAM (>85%)` (Windows) / `Auto-RAM (>85%)` (Android 13 and below)**: turns automatic RAM freeing above the threshold on or off. On Android 14 and above it is hidden.
4. **Privileges / permissions button**:
   - **On Windows:** **`🛡️ Run as Administrator (Standby List)`** restarts the app with Administrator rights (after a UAC prompt) to enable `C:\Windows\Temp` cleanup and the *Standby List* purge. With rights active it shows **`⚡ Administrator Mode Active`**.
   - **On Android:** **`🛡️ Usage Access`** opens the `PACKAGE_USAGE_STATS` permission settings, needed for the recently used apps list. When granted it shows **`⚡ Usage Active`**.

---

## 4. System Health Banner & 1-Click Optimization

### System Health Indicator
A colored dot and a title summarize the state on every reading:
- **On Windows**, based on RAM and CPU usage:
  - 🟢 **Optimal Performance**: RAM below `68%` and CPU below `70%`.
  - 🟡 **Moderate Load**: RAM between `68%` and `84%`, or CPU between `70%` and `89%`.
  - 🔴 **High Load**: RAM at or above `85%`, or CPU at or above `90%`.
- **On Android**, based on RAM only (same `68%` and `85%` thresholds), because processor frequency does not indicate load. The title also shows the average CPU frequency.

### Session Counters
- **`RAM RELEASED (SESSION)`**: total available memory gained, measured before and after each action, since you opened the app. Discarded standby cache is not added, because it already counted as available.
- **`CACHE CLEANED (SESSION)`**: disk space recovered by deleting temporary files during the session.

### Main button
- **On Windows — `🚀 OPTIMIZE ALL (1-CLICK)`**: runs in sequence:
  1. **RAM freeing** (*Working Sets*).
  2. **Standby List purge** only if the app runs as Administrator **and** you enabled that option in Settings (it is off by default).
  3. **Cleanup of temporary files** older than 7 days (`%TEMP%`, `C:\Windows\Temp` as Administrator, thumbnail cache) and, if enabled, a DNS cache flush.
  4. **Refresh** of gauges, process list and counters.
- **On Android 13 and below — `🚀 OPTIMIZE ALL (1-TAP)`**: asks to close background processes, purges cached user apps (if enabled in Settings) and cleans SylverOptimizer's cache.
- **On Android 14 and above — `📦 FREE UP SPACE (ANDROID)`**: opens Android's storage manager, which is what can actually free space on the phone.

---

## 5. Physical RAM & Cache Module

### Visual Elements
- **Header**: total installed physical memory (for example, `16.0 GB Total`).
- **Circular RAM gauge**: memory usage percentage and `used GB / total GB`. It turns amber or red under high memory pressure.
- **RAM history (60s)**: memory usage over the last minute.

### Details Grid
1. **In Use**: RAM occupied by the system and applications.
2. **Available**: RAM that can be assigned immediately (includes standby cache).
3. **Cache / Standby** *(Windows)* | **Kernel Cache** *(Android, `Cached + Buffers` from `/proc/meminfo`)*: memory used as disk cache.
4. **Commit (Paged)** *(Windows)* | **Swap / ZRAM** *(Android)*: committed virtual memory on Windows or compressed swap memory on Android.

### Action Buttons
- **On Windows:**
  - **`🧹 Release RAM (Working Sets)`**: trims *Working Sets* and shows how much available memory increased.
  - **`⚡ Purge RAM Cache (Standby)`**: empties the *Standby List* (requires Administrator). Not recommended: it forces apps to reread their data from disk.
- **On Android 13 and below:** **`🧹 Release RAM`** and **`⚡ Purge RAM Cache`** ask Android to close background processes. A note reminds you that closing apps usually costs more CPU and battery.
- **On Android 14 and above:** instead of the buttons, a note explains that the system does not allow closing other apps' processes.

---

## 6. Processor (CPU / SoC) & Cache Module

### Visual Elements
- **Info button (`ⓘ`)**: shows the processor or SoC model, logical cores, architecture (`x64` / `arm64-v8a`) and, on Android, the battery temperature.
- **Circular gauge**:
  - **On Windows**: CPU usage (%) calculated with `GetSystemTimes`.
  - **On Android**: average core frequency as a percentage of its maximum (*"of max freq."*). It is not CPU usage: Android does not let apps read it. It shows `N/A` if the device blocks the reading.
- **History (60s)**: CPU usage on Windows or average frequency on Android.

### Details Grid
- **On Windows**: **Processes**, **Threads**, **Handles** and **Temp Cache** (size of temporary files older than 7 days).
- **On Android**: **Cores**, **Battery Temp.** (`°C`, or `N/A` if the system does not report it) and **App Cache** (size of SylverOptimizer's cache).

### Cleanup Buttons
- **On Windows:**
  - **`🔍 Scan Cache`**: counts the temporary files older than 7 days and their size, **without deleting anything**.
  - **`🗑️ Clean Temp Cache (+ DNS)`**: deletes those files (files in use or read-only are skipped) and, if enabled, flushes the DNS cache.
- **On Android:**
  - **`🔍 Scan`** and **`🗑️ Clean app cache`**: measure and delete SylverOptimizer's cache.
  - **`📦 Free up space (Android Settings)`** (Android 13 and below; on Android 14+ it is the main button): opens the system storage manager.

---

## 7. Processes Panel (Windows) & Recently Used Apps (Android)

### On Windows: processes with the highest RAM usage
- Lists the **12 processes** with the largest *Working Set*: name, `PID` and RAM in `MB`.
- **`Release` button**: trims only that process and shows how much its *Working Set* dropped and how much available memory increased. While it works, the other buttons are disabled.
- **`🔄 Refresh` button**: refreshes the list (it also refreshes every 4 monitor cycles).

### On Android: recently used apps (12 h)
- Requires the **Usage Access** permission. Without it, the list is empty and explains how to grant it.
- Shows launchable apps used in the last 12 hours, with the time since last use (*"5 min ago"*). Android does not let an app see how much RAM each app uses.
- **Per-app button**: **`Release`** on Android 13 and below (asks to close its background processes) or **`Settings`** on Android 14 and above (opens the app in system settings so you can force-stop it).
- **`🔄 Refresh` button**: refreshes the list (it also refreshes every 30 seconds and when you return to the app).

---

## 8. Optimization & Activity Log

Event console with timestamps (`[HH:mm:ss]`):

- Logs app startup, permission status, available memory gained, cleanup results and the **Auto-Optimization** decisions (for example, when RAM stays high or the wait between trims grows).
- **On Windows**, unexpected errors appear as `⚠️ Unexpected error` in the banner and the log, without closing the app, and are saved with their details in `%LocalAppData%\SylverOptimizer\errors.log`.
- **`Clear Log` button**: empties the visible console history.

---

## 9. Settings Section & Color Themes

When you open **`⚙️ Settings`**, changes apply instantly and **are saved automatically**.

### 🎨 1. The 8 Color Themes (identical on Windows & Android)
1. **Emerald Cyber *(Default)***: deep dark with neon green (`#00E676`) and cyan blue (`#00B0FF`) accents.
2. **Arctic Ocean *(Blue / Cyan)***: deep navy blue with electric turquoise and sapphire accents.
3. **Amethyst Neon *(Purple / Synth)***: dark violet *synthwave* look with neon purple and magenta accents.
4. **Crimson Gaming *(Red / Gaming)***: high-contrast obsidian black with ruby red and orange accents.
5. **Solar Amber *(Amber / Gold)***: titanium charcoal with warm gold and amber accents.
6. **Crystal Light Mode *(Light Mode)***: bright interface with white cards and emerald green and blue accents.
7. **Dark Gray *(Gray / Graphite)***: neutral graphite and slate tones with silver and steel accents.
8. **Light Gray *(Gray / Silver)***: pearl gray and soft aluminum tones designed to reduce eye strain.

### 🧠 2. Automation & Preferences
- **Free RAM automatically above the threshold** (Windows and Android 13 and below): after each trim it waits until RAM drops 5 points below the threshold and, if a trim does not lower RAM durably, lengthens the wait between trims from 60 seconds up to 30 minutes.
- **RAM usage trigger threshold (`65%` to `95%`)**: `85%` by default.
- **Purge the Standby List when using 'Optimize All (1-Click)'** *(Windows)*: off by default and not recommended. If you used it in an earlier version, it was turned off once when updating; you can turn it back on.
- **Purge the standby RAM cache when using 'Optimize All (1-Tap)'** *(Android 13 and below)*: includes the purge of cached user apps in one-click.
- **Flush DNS cache when cleaning** *(Windows)*: runs `ipconfig /flushdns` together with the temporary file cleanup.
- **Telemetry refresh rate**: **`⚡ 0.5s`** (fast), **`⏱️ 1.0s`** (standard) or **`🍃 2.0s`** (power saving).
- **Local persistence**:
  - **On Windows**: `%LocalAppData%\SylverOptimizer\settings.json`.
  - **On Android**: the app's private `SharedPreferences` (`sylver_optimizer_settings`).
- **`🔄 Restore Defaults` (Windows) / `🔄 Restore` (Android) button**: goes back to the *Emerald Cyber* theme and all factory values.

---

## 10. Frequently Asked Questions & Usage Tips (FAQ)

### ❓ Will any program close or will I lose data when I press "Free RAM"?
- **On Windows:** **no**. `EmptyWorkingSet` does not close applications or delete documents; it only removes pages from the working set, which are loaded again when the program needs them.
- **On Android 13 and below:** `killBackgroundProcesses` only closes background processes; the app on screen and your saved data are not touched. The closed app will take a bit longer to open next time.

### ❓ Why is the "freed RAM" sometimes small or zero?
Because it is a real measurement of the increase in available memory. Standby cache already counted as available, and trimmed pages with unsaved changes do not become available immediately. A small figure is not an error.

### ❓ Why don't "Free RAM" and "Auto-RAM" appear on Android 14 and above?
Since Android 14, the system only lets an app close its own processes. Android manages the memory of other apps and frees it when needed. To close a specific app, use its **`Settings`** button in the list and choose *Force stop*.

### ❓ Why does Android show CPU frequency instead of usage?
Since Android 8, apps cannot read real processor usage (`/proc/stat`). The average frequency relative to the maximum is the closest real data available. If the device does not allow reading it either, you will see `N/A`.

### ❓ What is the "🛡️ Usage Access" button for on Android?
For privacy, Android only reveals which apps were used recently if you grant the **Usage Access (`PACKAGE_USAGE_STATS`)** permission. SylverOptimizer uses it for the recently used apps list.

### ❓ Why doesn't the cleanup delete every temporary file?
To avoid breaking anything: it only deletes files older than 7 days (a recent temporary file may still be needed, for example by an installer waiting for a restart) and skips files in use or read-only. It also leaves `C:\Windows\Prefetch` alone, which Windows uses to start apps faster.

### ❓ What does "Swap / ZRAM" mean on Android?
Most Android devices reserve a block of compressed memory called **ZRAM** to hold rarely used pages. `Swap / ZRAM` shows how much of that virtual memory the device is using, just like `Commit (Paged)` on Windows.

### ❓ When should I use "Purge RAM Cache (Standby)" on Windows?
Almost never. The *Standby List* is Windows' disk cache and already counts as available memory; emptying it forces data to be reread from disk. It only makes sense for occasional tests, such as measuring cold-start load times.
