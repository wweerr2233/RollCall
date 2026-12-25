@echo off
cd /d "%~dp0"
where javaw >nul 2>nul
if %errorlevel%==0 (
  start "" javaw -jar "%~dp0RollCall.jar"
) else (
  java -jar "%~dp0RollCall.jar"
)
