;  ER-Maker - script Inno Setup 6 (https://jrsoftware.org/isinfo.php)
;  Crea un installer con procedura guidata, scorciatoie, associazione file .erm e disinstallatore.
;  Si compila da build-installer.bat dopo "gradle jpackageImage".

#ifndef AppVersion
  #define AppVersion "3.0.0"
#endif
#define AppName   "ER-Maker"
#define AppExe    "ER-Maker.exe"
#define SourceDir "..\build\jpackage\ER-Maker"

[Setup]
AppId={{B3F1C2A4-7D58-4E1B-9C0A-5E2D6F8A1B34}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher=ER-Maker
DefaultDirName={autopf}\{#AppName}
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
OutputDir=..\dist
OutputBaseFilename=ER-Maker-Setup-{#AppVersion}
SetupIconFile=er-maker.ico
UninstallDisplayIcon={app}\{#AppExe}
UninstallDisplayName={#AppName}
LicenseFile=LICENSE.txt
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
ArchitecturesInstallIn64BitMode=x64
ArchitecturesAllowed=x64
; installazione per utente (senza amministratore) oppure per tutti gli utenti, a scelta
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
ChangesAssociations=yes
CloseApplications=yes

[Languages]
Name: "italian"; MessagesFile: "compiler:Languages\Italian.isl"
Name: "english"; MessagesFile: "compiler:Default.isl"

[CustomMessages]
italian.AssocTask=Associa i file .erm a ER-Maker
english.AssocTask=Associate .erm files with ER-Maker
italian.RemoveData=Vuoi eliminare anche le impostazioni e i salvataggi automatici di ER-Maker?%n%nI tuoi progetti nella cartella Documenti\ER-Maker NON verranno cancellati.
english.RemoveData=Do you also want to delete ER-Maker settings and autosave data?%n%nYour projects in Documents\ER-Maker will NOT be deleted.
italian.LaunchApp=Avvia ER-Maker
english.LaunchApp=Launch ER-Maker

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked
Name: "assoc"; Description: "{cm:AssocTask}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: recursesubdirs createallsubdirs ignoreversion

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\{#AppExe}"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppExe}"; Tasks: desktopicon

[Registry]
Root: HKA; Subkey: "Software\Classes\.erm"; ValueType: string; ValueName: ""; ValueData: "ERMaker.Project"; Flags: uninsdeletevalue; Tasks: assoc
Root: HKA; Subkey: "Software\Classes\ERMaker.Project"; ValueType: string; ValueName: ""; ValueData: "ER-Maker Project"; Flags: uninsdeletekey; Tasks: assoc
Root: HKA; Subkey: "Software\Classes\ERMaker.Project\DefaultIcon"; ValueType: string; ValueName: ""; ValueData: "{app}\{#AppExe},0"; Tasks: assoc
Root: HKA; Subkey: "Software\Classes\ERMaker.Project\shell\open\command"; ValueType: string; ValueName: ""; ValueData: """{app}\{#AppExe}"" ""%1"""; Tasks: assoc

[Run]
Filename: "{app}\{#AppExe}"; Description: "{cm:LaunchApp}"; Flags: nowait postinstall skipifsilent

[Code]
procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  DataDir: String;
begin
  if CurUninstallStep = usPostUninstall then
  begin
    DataDir := ExpandConstant('{userappdata}\ER-Maker');
    if DirExists(DataDir) then
      if MsgBox(CustomMessage('RemoveData'), mbConfirmation, MB_YESNO or MB_DEFBUTTON2) = IDYES then
        DelTree(DataDir, True, True, True);
  end;
end;
