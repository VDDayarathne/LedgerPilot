@echo off
setlocal
set "LP_LOG=%~dp0harden-mysql-last-run.log"
>"%LP_LOG%" echo LedgerPilot MySQL administrator launcher entered.
set "LP_MODE="
if "%~1"=="--diagnose" set "LP_MODE=-Diagnose"
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -File "%~dp0mysql-admin-bootstrap.ps1" %LP_MODE%
set "LP_RESULT=%ERRORLEVEL%"
>>"%LP_LOG%" echo Launcher exit code: %LP_RESULT%
echo.
echo Diagnostic log: "%LP_LOG%"
if not "%LP_RESULT%"=="0" echo The fix did not complete. Keep the error above; MySQL must still be verified.
if "%LP_RESULT%"=="0" if not "%LP_MODE%"=="-Diagnose" echo Fix verified. Restart LedgerPilot from an ordinary, non-administrator window.
if not "%~1"=="--no-pause" if not "%~2"=="--no-pause" pause
exit /b %LP_RESULT%
