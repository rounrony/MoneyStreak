@echo off
cd /d "%~dp0.."

if not exist src echo ERROR: no "src" folder found next to test_bat - this script expects to live in a "test_bat" subfolder right next to src and run.bat & pause & exit /b 1

if "%~1"=="" echo ERROR: missing scenario argument. Double-click one of the demo_*.bat files instead, or run: seed_demo.bat ^<scenario^> & pause & exit /b 1

echo Compiling...
if exist out rmdir /s /q out
mkdir out
powershell -NoProfile -ExecutionPolicy Bypass -Command "javac -encoding UTF-8 -d out (Get-ChildItem -Recurse -Filter *.java -Path src).FullName"

echo Seeding demo data: %1
java -cp out moneystreak.tools.DemoSeeder %1

pause
