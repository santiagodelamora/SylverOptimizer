#define MyAppName "SylverOptimizer"
; The version comes from the command line (ISCC /DMyAppVersion=X.Y.Z), read from the VERSION file at the repository root
#ifndef MyAppVersion
  #error Missing version: compile with ISCC /DMyAppVersion=X.Y.Z (Crear_Instalador.bat and the release workflow do this)
#endif
#define MyAppPublisher "Santiago De la Mora"
#define MyAppURL "https://github.com/santiagodelamora/SylverOptimizer_Crossplatform_Application"
#define MyAppExeName "SylverOptimizer.exe"

[Setup]
AppId={{8D4F62C9-3B9A-4E71-9E12-7A9C8F5011B4}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} {#MyAppVersion}
AppPublisher={#MyAppPublisher}
AppPublisherURL={#MyAppURL}
AppSupportURL={#MyAppURL}
AppUpdatesURL={#MyAppURL}
DefaultDirName={autopf}\{#MyAppName}
DefaultGroupName={#MyAppName}
DisableProgramGroupPage=yes
PrivilegesRequired=admin
PrivilegesRequiredOverridesAllowed=dialog
OutputDir=Output
OutputBaseFilename=SylverOptimizer_Setup_v{#MyAppVersion}
LicenseFile=..\..\LICENSE
SetupIconFile=..\Assets\app.ico
UninstallDisplayIcon={app}\{#MyAppExeName}
Compression=lzma2/ultra64
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64
ArchitecturesInstallIn64BitMode=x64
; The wizard follows the Windows display language, like the app: English for en-*, Spanish for es-*.
; Any other language shows the Select Language dialog with Spanish preselected (the first entry in
; [Languages]), the same fallback the app uses. /LANG=english or /LANG=spanish skips the detection.
LanguageDetectionMethod=uilanguage
ShowLanguageDialog=auto
; Installers up to 1.2.0 only had Spanish, so their uninstall entry records "spanish": reusing it
; would keep showing a Spanish wizard to English speakers who update from those versions.
UsePreviousLanguage=no

[Languages]
; Spanish goes first: it is the default language and the fallback for other Windows languages
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[Files]
Source: "..\publish\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "..\..\README.md"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\..\README.en.md"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\..\LICENSE"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{autoprograms}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "{cm:LaunchProgram,{#StringChange(MyAppName, '&', '&&')}}"; Flags: nowait postinstall skipifsilent shellexec
