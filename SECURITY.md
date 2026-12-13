# 🔒 Política de Seguridad / Security Policy

> 🌐 **Idioma / Language:** [🇪🇸 Español](#-español--política-de-seguridad) | [🇺🇸 English](#-english--security-policy)

---

## 🇪🇸 Español — Política de Seguridad

### Versiones con soporte

Solo la última versión publicada en [GitHub Releases](https://github.com/santiagodelamora/SylverOptimizer_Crossplatform_Application/releases/latest) recibe correcciones de seguridad.

### Cómo reportar una vulnerabilidad

**No abras un issue público.** Usa el reporte privado de GitHub:

1. Ve a la pestaña **Security** del repositorio.
2. Haz clic en **Report a vulnerability**, o abre directamente [este formulario](https://github.com/santiagodelamora/SylverOptimizer_Crossplatform_Application/security/advisories/new).

Puedes escribir el reporte en español o en inglés. Incluye:

- La plataforma (Windows o Android) y la versión de SylverOptimizer.
- Qué ocurre y qué impacto tiene.
- Los pasos para reproducirlo y, si aplica, si la app corría como Administrador.

### Qué conviene reportar

SylverOptimizer usa APIs nativas, puede ejecutarse como Administrador en Windows y borra archivos temporales. Por eso nos interesa especialmente:

- Escalada de privilegios o ejecución de código a través de la app o del instalador.
- Borrado o modificación de archivos fuera de las carpetas previstas (por ejemplo, siguiendo junctions o symlinks).
- Problemas en la firma o la integridad de los instaladores y los APK publicados.

### Qué pasa después

Recibirás una respuesta en el mismo reporte; puede tardar unos días. Te avisaremos cuando la corrección esté publicada y, si quieres, se te dará crédito en el aviso de seguridad. Por favor, no publiques los detalles hasta que haya una versión corregida.

---

## 🇺🇸 English — Security Policy

### Supported versions

Only the latest version published on [GitHub Releases](https://github.com/santiagodelamora/SylverOptimizer_Crossplatform_Application/releases/latest) receives security fixes.

### How to report a vulnerability

**Do not open a public issue.** Use GitHub's private reporting:

1. Go to the repository's **Security** tab.
2. Click **Report a vulnerability**, or open [this form](https://github.com/santiagodelamora/SylverOptimizer_Crossplatform_Application/security/advisories/new) directly.

You can write the report in English or Spanish. Include:

- The platform (Windows or Android) and the SylverOptimizer version.
- What happens and what its impact is.
- Steps to reproduce it and, if relevant, whether the app was running as Administrator.

### What to report

SylverOptimizer uses native APIs, can run as Administrator on Windows, and deletes temporary files. We are especially interested in:

- Privilege escalation or code execution through the app or the installer.
- Deleting or modifying files outside the intended folders (for example, by following junctions or symlinks).
- Problems with the signature or integrity of the published installers and APKs.

### What happens next

You will get a reply in the same report; it may take a few days. We will let you know when the fix is released and, if you wish, credit you in the security advisory. Please do not publish the details until a fixed version is available.
