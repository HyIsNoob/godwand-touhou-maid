@echo off
setlocal
cd /d "%~dp0"
set "PYTHONUTF8=1"
if not "%~1"=="" (
    python tools\release.py %*
    exit /b
)

:menu
echo.
echo God Wand: Touhou Little Maid Compat - CurseForge
echo [1] Build, collect release files and preview
echo [2] Collect existing JARs and preview
echo [3] Preview staged release files
echo [4] Check CurseForge token
echo [5] Upload staged JARs as Release
echo [6] Upload staged JARs as Beta
echo [0] Exit
choice /C 1234560 /N /M "Choose: "
set "option=%errorlevel%"
if "%option%"=="7" exit /b 0
if "%option%"=="1" python tools\release.py --build
if "%option%"=="2" python tools\release.py --stage
if "%option%"=="3" python tools\release.py --dry-run
if "%option%"=="4" python tools\release.py --check-token
if "%option%"=="5" python tools\release.py --upload
if "%option%"=="6" python tools\release.py --upload --release-type beta
pause
goto menu
