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
italian.RemoveData=Vuoi eliminare anche TUTTI i dati di ER-Maker?%n%n - Impostazioni e salvataggi automatici (AppData\ER-Maker)%n - I tuoi progetti ed esportazioni (Documenti\ER-Maker)%n - La cartella del programma%n%nATTENZIONE: i progetti in Documenti\ER-Maker verranno cancellati e non potranno essere recuperati.
english.RemoveData=Do you also want to delete ALL ER-Maker data?%n%n - Settings and autosaves (AppData\ER-Maker)%n - Your projects and exports (Documents\ER-Maker)%n - The program folder%n%nWARNING: projects in Documents\ER-Maker will be deleted and cannot be recovered.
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

[UninstallDelete]
; la cartella principale viene sempre rimossa (anche i file creati dopo l'installazione: log, ecc.)
Type: filesandordirs; Name: "{app}"

[Code]
procedure RemoveDirIfExists(const Dir: String);
begin
  if (Dir <> '') and DirExists(Dir) then
    DelTree(Dir, True, True, True);
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  DeleteData: Boolean;
begin
  if CurUninstallStep = usPostUninstall then
  begin
    // Una sola domanda (predefinito: Si) perche' i progetti in Documenti non sono recuperabili.
    // In disinstallazione silenziosa (/SILENT, /VERYSILENT) si cancella tutto senza chiedere.
    DeleteData := UninstallSilent or
      (MsgBox(CustomMessage('RemoveData'), mbConfirmation, MB_YESNO or MB_DEFBUTTON1) = IDYES);
    if DeleteData then
    begin
      // AppData: impostazioni, ripristino, log
      RemoveDirIfExists(ExpandConstant('{userappdata}\ER-Maker'));
      RemoveDirIfExists(ExpandConstant('{localappdata}\ER-Maker'));
      // Documenti: progetti ed esportazioni. ER-Maker usa %USERPROFILE%\Documents anche quando
      // Documenti e' reindirizzata (es. OneDrive), quindi si controllano entrambe le posizioni.
      RemoveDirIfExists(ExpandConstant('{userdocs}\ER-Maker'));
      RemoveDirIfExists(GetEnv('USERPROFILE') + '\Documents\ER-Maker');
    end;
    // Cartella principale (il disinstallatore stesso viene eliminato da Inno Setup alla chiusura)
    RemoveDirIfExists(ExpandConstant('{app}'));
  end;
end;
