# 🤝 Guía de Contribución / Contribution Guide

> 🌐 **Idioma / Language:** [🇪🇸 Español](#-español--guía-de-contribución) | [🇺🇸 English](#-english--contribution-guide)

---

## 🇪🇸 Español — Guía de Contribución

¡Gracias por tu interés en contribuir a **SylverOptimizer**! Este documento detalla las reglas de flujo de trabajo, formato de commits y estándares técnicos para colaborar en el repositorio.

### 1. Flujo de Ramas (Git Workflow)

El repositorio cuenta con dos ramas principales:
- **`estable`**: Rama de producción con versiones listas para el usuario final. **Nunca envíes commits ni Pull Requests directamente a `estable`.**
- **`desarrollo`**: Rama principal de integración donde se concentra todo el trabajo nuevo.

**Pasos para colaborar:**
1. Haz un *Fork* del repositorio o clónalo si eres colaborador directo.
2. Asegúrate de partir siempre desde la rama `desarrollo` actualizada:
   ```powershell
   git checkout desarrollo
   git pull origin desarrollo
   ```
3. Crea una rama descriptiva para tu cambio:
   - `feat/nombre-de-funcion` (nuevas características)
   - `fix/descripcion-del-bug` (corrección de errores)
   - `refactor/componente` (mejoras internas de código)
   - `docs/tema` (actualización de documentación)
   ```powershell
   git checkout -b feat/mi-nueva-mejora
   ```

### 2. Regla de Commits Bilingües (Inglés y Español)

Todos los mensajes de commit (`git commit`) **deben escribirse de forma bilingüe (Inglés y Español)** siguiendo el formato *Conventional Commits*:

```text
<tipo>: <resumen en inglés> / <resumen en español>

EN: <Explicación detallada en inglés de qué se cambió y por qué.>

ES: <Explicación detallada en español de qué se cambió y por qué.>
```

**Tipos permitidos (`<tipo>`):** `feat`, `fix`, `refactor`, `docs`, `style`, `perf`, `chore`, `ci`.

**Ejemplo real del proyecto:**
```text
feat: add custom refresh rate selector / agregar selector de frecuencia de actualización

EN: Add 0.5s, 1.0s, and 2.0s telemetry interval options in the Settings panel and persist the selection in settings.json.

ES: Agrega las opciones de intervalo de telemetría de 0.5s, 1.0s y 2.0s en el panel de Configuración y guarda la selección en settings.json.
```

### 3. Requisitos del Entorno de Desarrollo

**Para la versión de Windows (`windows/`):**
- **Sistema Operativo:** Windows 10 o Windows 11 (x64).
- **SDK:** [.NET 10.0 SDK](https://dotnet.microsoft.com/download/dotnet/10.0) (`net10.0-windows` con soporte para WPF).
- **IDE recomendado:** Visual Studio 2022/2026, JetBrains Rider o VS Code (con extensión C# Dev Kit).
- **Opcional (para generar instalador):** [Inno Setup 6](https://jrsoftware.org/isinfo.php) para compilar `windows/Installer/SylverOptimizer.iss`.

**Para la versión de Android (`android/`):**
- **JDK:** Java 17 o superior.
- **SDK:** Android SDK Platform 35 (`minSdk = 26`, `targetSdk = 35`). Gradle 8.10.2 lo provee el wrapper (`gradlew` / `gradlew.bat`); no hace falta instalarlo.
- **IDE recomendado:** Android Studio Ladybug o superior (Kotlin 2.0 + Jetpack Compose).

### 4. Compilación y Pruebas Locales

Antes de abrir un Pull Request, verifica que la plataforma modificada compile sin errores en modo `Release`:

```powershell
# 🖥️ Compilar y probar versión Windows
cd windows
dotnet restore
dotnet build SylverOptimizer.csproj --configuration Release
dotnet run --configuration Release

# 📱 Compilar APK versión Android (el Gradle wrapper descarga Gradle 8.10.2 si hace falta)
# Sin el keystore de producción el APK de release sale sin firmar: sirve igual para validar R8
cd ../android
.\gradlew.bat assembleRelease
```

### 5. Estándares de Código y Diseño

- **Formato:** Respeta las reglas definidas en [`.editorconfig`](./.editorconfig) (indentación de 4 espacios en C# y XAML, codificación UTF-8).
- **APIs Nativas (`P/Invoke`):** Cualquier llamada nueva a `kernel32.dll`, `psapi.dll`, `ntdll.dll` o `advapi32.dll` debe declararse en [`windows/Services/NativeMethods.cs`](./windows/Services/NativeMethods.cs) manejando adecuadamente permisos e impidiendo bloqueos en el hilo de interfaz gráfica (UI Thread).
- **Temas Dinámicos:** Si agregas controles visuales en [`windows/MainWindow.xaml`](./windows/MainWindow.xaml) o en [`android/`](./android), utiliza recursos dinámicos para que sean compatibles con los **8 temas de color** gestionados por [`windows/Services/AppSettingsService.cs`](./windows/Services/AppSettingsService.cs) y [`android/app/src/main/java/com/sylveroptimizer/android/services/AppSettingsService.kt`](./android/app/src/main/java/com/sylveroptimizer/android/services/AppSettingsService.kt).
- **Documentación Bilingüe:** Si tu cambio modifica la interfaz o añade una funcionalidad visible para el usuario, actualiza tanto la documentación en español ([`README.md`](./README.md), [`MANUAL_DE_USUARIO.md`](./MANUAL_DE_USUARIO.md)) como en inglés ([`README.en.md`](./README.en.md), [`USER_MANUAL.en.md`](./USER_MANUAL.en.md)).
- **Licencia (`GNU GPLv3`):** Al enviar una contribución a este repositorio, aceptas que tu código sea distribuido bajo los términos de la licencia **[GNU General Public License v3.0](./LICENSE)**.

### 6. Publicar una Release (mantenedores)

Las releases las publica [`.github/workflows/release.yml`](./.github/workflows/release.yml) cuando se sube un tag `vX.Y.Z`. El workflow compila el instalador de Windows y el APK firmado de Android, y los publica en *GitHub Releases*.

**Requisitos:**
- Permiso de escritura en el repositorio y [GitHub CLI](https://cli.github.com/) (`gh`) para revisar el resultado.
- Los secrets de firma de Android en *Settings → Secrets and variables → Actions*: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` y `ANDROID_KEY_PASSWORD`. Si falta alguno, el release falla: un APK firmado con otra llave no se instala encima de las versiones publicadas.

**Pasos:**
1. En `desarrollo`, cambia el número del archivo [`VERSION`](./VERSION) siguiendo `MAYOR.MENOR.PARCHE` (menor y parche deben ser menores que 100, porque de ellos sale el `versionCode` de Android). Haz commit y súbelo:
   ```text
   chore: bump version to 1.3.0 / subir la versión a 1.3.0
   ```
2. Abre un Pull Request de `desarrollo` a `estable`, espera a que pase el CI y fusiónalo.
3. Crea un tag anotado sobre la punta de `estable` y súbelo. El tag debe ser `v` + el contenido de `VERSION`:
   ```powershell
   git fetch origin
   git tag -a v1.3.0 origin/estable -m "SylverOptimizer v1.3.0"
   git push origin v1.3.0
   ```
4. Sigue el workflow y revisa la release publicada:
   ```powershell
   gh run list --workflow release.yml --limit 1
   gh release view v1.3.0
   ```

**Qué se publica:**
- `SylverOptimizer_Setup_vX.Y.Z.exe` y `SylverOptimizer_Android_vX.Y.Z.apk`, más copias con nombre fijo (`SylverOptimizer_Setup.exe` y `SylverOptimizer_Android.apk`). Los enlaces `releases/latest/download/` del README apuntan a las copias de nombre fijo, así que no hay que cambiarlos entre versiones.
- Notas de la release generadas a partir de los Pull Requests fusionados desde la release anterior.

**Si algo falla:**
- *La versión X.Y.Z no coincide con el archivo VERSION*: el tag no corresponde a `VERSION` en `estable`. Borra el tag (`git push origin :refs/tags/vX.Y.Z` y `git tag -d vX.Y.Z`), corrige `VERSION` por el flujo normal y vuelve a crear el tag.
- *Faltan secrets de firma de Android*: configura los cuatro secrets y vuelve a ejecutar el workflow fallido desde la pestaña *Actions*.
- Ejecutar el workflow a mano (*Run workflow*, con la versión como entrada) solo compila y sube los instaladores como artefactos del workflow; no publica la release.

---

## 🇺🇸 English — Contribution Guide

Thank you for your interest in contributing to **SylverOptimizer**! This document outlines our branching workflow, bilingual commit conventions, and technical standards.

### 1. Branching Workflow

The repository maintains two main branches:
- **`estable`**: Production branch containing stable releases. **Never push or open Pull Requests directly against `estable`.**
- **`desarrollo`**: Primary integration branch where all active development takes place.

**Steps to contribute:**
1. Fork the repository (or clone it directly if you have collaborator access).
2. Always branch off from an up-to-date `desarrollo` branch:
   ```powershell
   git checkout desarrollo
   git pull origin desarrollo
   ```
3. Create a descriptive branch for your work:
   - `feat/feature-name` (new features)
   - `fix/bug-description` (bug fixes)
   - `refactor/component-name` (code refactoring)
   - `docs/topic` (documentation updates)
   ```powershell
   git checkout -b feat/my-new-feature
   ```

### 2. Bilingual Commit Message Rule (English & Spanish)

All Git commit messages (`git commit`) **must be written bilingually in both English and Spanish** following the structure below:

```text
<type>: <English summary> / <Spanish summary>

EN: <Detailed explanation in English of what changed and why.>

ES: <Detailed explanation in Spanish of what changed and why.>
```

**Allowed types (`<type>`):** `feat`, `fix`, `refactor`, `docs`, `style`, `perf`, `chore`, `ci`.

### 3. Development Environment Requirements

**For the Windows Desktop version (`windows/`):**
- **Operating System:** Windows 10 or Windows 11 (x64).
- **SDK:** [.NET 10.0 SDK](https://dotnet.microsoft.com/download/dotnet/10.0) (`net10.0-windows` with WPF workload).
- **Recommended IDE:** Visual Studio 2022/2026, JetBrains Rider, or VS Code (with C# Dev Kit).
- **Optional (for building the installer):** [Inno Setup 6](https://jrsoftware.org/isinfo.php) to compile `windows/Installer/SylverOptimizer.iss`.

**For the Android Mobile version (`android/`):**
- **JDK:** Java 17 or newer.
- **SDK:** Android SDK Platform 35 (`minSdk = 26`, `targetSdk = 35`). Gradle 8.10.2 is provided by the wrapper (`gradlew` / `gradlew.bat`); no separate install is needed.
- **Recommended IDE:** Android Studio Ladybug or newer (Kotlin 2.0 + Jetpack Compose).

### 4. Building & Testing Locally

Before submitting a Pull Request, ensure the modified target builds cleanly in `Release` configuration:

```powershell
# 🖥️ Build & run Windows Desktop version
cd windows
dotnet restore
dotnet build SylverOptimizer.csproj --configuration Release
dotnet run --configuration Release

# 📱 Build Android APK (the Gradle wrapper downloads Gradle 8.10.2 if needed)
# Without the production keystore the release APK is unsigned: it still validates R8
cd ../android
.\gradlew.bat assembleRelease
```

### 5. Coding & UI Standards

- **Formatting:** Follow the rules in [`.editorconfig`](./.editorconfig) (4-space indentation for C# and XAML, UTF-8 encoding).
- **Native Win32/NT APIs (`P/Invoke`):** Place all native signatures in [`windows/Services/NativeMethods.cs`](./windows/Services/NativeMethods.cs), handle privilege/access exceptions gracefully, and keep heavy operations off the WPF UI thread.
- **Dynamic Color Themes:** Any new UI elements in [`windows/MainWindow.xaml`](./windows/MainWindow.xaml) or [`android/`](./android) must adapt seamlessly to all **8 color themes** defined in [`windows/Services/AppSettingsService.cs`](./windows/Services/AppSettingsService.cs) and [`android/app/src/main/java/com/sylveroptimizer/android/services/AppSettingsService.kt`](./android/app/src/main/java/com/sylveroptimizer/android/services/AppSettingsService.kt).
- **Bilingual Documentation:** User-facing changes should be reflected in both the Spanish ([`README.md`](./README.md), [`MANUAL_DE_USUARIO.md`](./MANUAL_DE_USUARIO.md)) and English ([`README.en.md`](./README.en.md), [`USER_MANUAL.en.md`](./USER_MANUAL.en.md)) documentation.
- **License (`GNU GPLv3`):** By submitting a contribution to this repository, you agree that your work will be licensed under the **[GNU General Public License v3.0](./LICENSE)**.

### 6. Publishing a Release (maintainers)

Releases are published by [`.github/workflows/release.yml`](./.github/workflows/release.yml) when a `vX.Y.Z` tag is pushed. The workflow builds the Windows installer and the signed Android APK, and publishes them on *GitHub Releases*.

**Requirements:**
- Write access to the repository and [GitHub CLI](https://cli.github.com/) (`gh`) to check the result.
- The Android signing secrets under *Settings → Secrets and variables → Actions*: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. If any is missing, the release fails: an APK signed with a different key does not install over the published versions.

**Steps:**
1. On `desarrollo`, change the number in the [`VERSION`](./VERSION) file following `MAJOR.MINOR.PATCH` (minor and patch must be below 100, because the Android `versionCode` is built from them). Commit and push it:
   ```text
   chore: bump version to 1.3.0 / subir la versión a 1.3.0
   ```
2. Open a Pull Request from `desarrollo` to `estable`, wait for CI to pass and merge it.
3. Create an annotated tag on the tip of `estable` and push it. The tag must be `v` + the contents of `VERSION`:
   ```powershell
   git fetch origin
   git tag -a v1.3.0 origin/estable -m "SylverOptimizer v1.3.0"
   git push origin v1.3.0
   ```
4. Follow the workflow and check the published release:
   ```powershell
   gh run list --workflow release.yml --limit 1
   gh release view v1.3.0
   ```

**What gets published:**
- `SylverOptimizer_Setup_vX.Y.Z.exe` and `SylverOptimizer_Android_vX.Y.Z.apk`, plus fixed-name copies (`SylverOptimizer_Setup.exe` and `SylverOptimizer_Android.apk`). The README's `releases/latest/download/` links point to the fixed-name copies, so they do not change between versions.
- Release notes generated from the Pull Requests merged since the previous release.

**If something fails:**
- *La versión X.Y.Z no coincide con el archivo VERSION* (the workflow errors are in Spanish): the tag does not match `VERSION` on `estable`. Delete the tag (`git push origin :refs/tags/vX.Y.Z` and `git tag -d vX.Y.Z`), fix `VERSION` through the normal flow and create the tag again.
- *Faltan secrets de firma de Android*: set the four secrets and re-run the failed workflow from the *Actions* tab.
- Running the workflow manually (*Run workflow*, with the version as input) only builds the installers and uploads them as workflow artifacts; it does not publish the release.

