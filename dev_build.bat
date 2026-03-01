@echo off
REM NoitaCraft 开发脚本
REM 1. 清除Gradle进程
REM 2. 版本号 c += 1
REM 3. Build
REM 4. Run Client

cd /d "%~dp0"

echo === Step 1: Killing Gradle processes ===
call gradlew.bat --stop 2>nul
taskkill /F /IM java.exe 2>nul
timeout /t 2 /nobreak >nul

echo.
echo === Step 2: Incrementing version ===

REM 读取当前版本
for /f "tokens=2 delims==" %%a in ('findstr "^mod_version=" gradle.properties') do set CURRENT_VERSION=%%a
echo Current version: %CURRENT_VERSION%

REM 解析版本号 a.b.c
for /f "tokens=1,2,3 delims=." %%a in ("%CURRENT_VERSION%") do (
    set MAJOR=%%a
    set MINOR=%%b
    set PATCH=%%c
)

REM c += 1
set /a NEW_PATCH=%PATCH%+1
set NEW_VERSION=%MAJOR%.%MINOR%.%NEW_PATCH%

REM 更新 gradle.properties
powershell -Command "(Get-Content gradle.properties) -replace '^mod_version=.*', 'mod_version=%NEW_VERSION%' | Set-Content gradle.properties"

echo New version: %NEW_VERSION%

echo.
echo === Step 3: Building ===
call gradlew.bat build --warning-mode=none
if errorlevel 1 (
    echo Build failed!
    pause
    exit /b 1
)

echo.
echo === Step 4: Running Client ===
call gradlew.bat runClient