@echo off
setlocal DisableDelayedExpansion
cd /d "%~dp0" || exit /b 1
echo Restoring ShanWu-1.0-Win64.zip ...
powershell.exe -NoProfile -Command "$ErrorActionPreference='Stop'; $zip='ShanWu-1.0-Win64.zip'; $tmp=$zip+'.partial'; if(!(Test-Path -LiteralPath $zip)){ $s=[IO.File]::Open($tmp,'CreateNew','Write'); try { 1..40 | ForEach-Object { $p=[IO.File]::OpenRead(('parts/part-{0:D3}' -f $_)); try{$p.CopyTo($s)}finally{$p.Dispose()} } } finally {$s.Dispose()} ; if((Get-FileHash -LiteralPath $tmp).Hash -ne '8f3b2f099744c6dc48ddd03a89bc34ee1932b64bfdee09f9a14db1b007678346'){throw 'Checksum failed'}; Move-Item -LiteralPath $tmp -Destination $zip }; if((Get-FileHash -LiteralPath $zip).Hash -ne '8f3b2f099744c6dc48ddd03a89bc34ee1932b64bfdee09f9a14db1b007678346'){throw 'Check existing ZIP'}"
if errorlevel 1 (
 echo Failed. Extract the full download to a new short path and retry.
 pause
 exit /b 1
)
echo Verified. Extract ShanWu-1.0-Win64.zip and run Start.cmd.
pause
