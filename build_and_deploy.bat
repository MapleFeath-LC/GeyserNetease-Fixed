@echo off
setlocal
title Geyser NetEase Extension - Build and Deploy

set "ROOT=%~dp0"
set "JAR=%ROOT%build\libs\GeyserNeteaseExtension.jar"
set "EXT=E:\MC_Server\GeyserNetease_ModPlugin\plugins\Geyser-Spigot\extensions\GeyserNeteaseExtension.jar"

cd /d "%ROOT%"

echo ==================================================
echo  Geyser NetEase Extension - Build and Deploy
echo ==================================================
echo.

echo [1/4] Building extension (offline first, then online)...
call "%ROOT%gradlew.bat" build -x test --offline --console=plain
if errorlevel 1 (
    echo.
    echo [INFO] Offline build failed; retrying online...
    call "%ROOT%gradlew.bat" build -x test --console=plain
    if errorlevel 1 goto :fail
)

if not exist "%JAR%" (
    echo [ERROR] Build output not found: %JAR%
    goto :fail
)
echo [1/4] Build OK: %JAR%

echo.
echo [2/4] Backing up current extension...
if exist "%EXT%" (
    copy /y "%EXT%" "%EXT%.bak" >nul
    if errorlevel 1 (
        echo [WARN] Backup failed - Geyser may be running and locking the jar.
    ) else (
        echo        Backup: %EXT%.bak
    )
) else (
    echo        No existing extension; skip backup.
)

echo.
echo [3/4] Deploying new extension...
if not exist "E:\MC_Server\GeyserNetease_ModPlugin\plugins\Geyser-Spigot\extensions" (
    echo [ERROR] Target folder not found.
    goto :fail
)
copy /y "%JAR%" "%EXT%" >nul
if errorlevel 1 (
    echo [ERROR] Copy failed. Stop Geyser/server first ^(jar is locked^).
    goto :fail
)
echo        Deployed: %EXT%

echo.
echo [4/4] Done. Restart Geyser to load the extension.
echo.
echo Self-test after Geyser is up:
echo   set VECTOR_BRIDGE_SELFTEST=127.0.0.1:25565
echo   cd /d D:\VQ
echo   Program.exe --tan_host --TanHostInfoFile D:\VQ\tan_host_info.json --no-ui --logger
echo.
pause
exit /b 0

:fail
echo.
echo BUILD/DEPLOY FAILED - see output above.
echo.
pause
exit /b 1
