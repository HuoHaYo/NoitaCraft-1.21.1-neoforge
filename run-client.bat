@echo off
cd /d "%~dp0"
echo Starting NoitaCraft Client...
echo.
.\gradlew.bat runClient
pause
