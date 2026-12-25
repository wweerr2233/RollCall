@echo off
cd /d "%~dp0"
if not exist build mkdir build
javac -encoding UTF-8 --release 17 -d build src\RollCall.java
if errorlevel 1 (
  echo Build FAILED.
  pause
  exit /b 1
)
jar --create --file RollCall.jar --main-class RollCall -C build .
if errorlevel 1 (
  echo Packaging FAILED.
  pause
  exit /b 1
)
echo Build OK: %~dp0RollCall.jar
pause