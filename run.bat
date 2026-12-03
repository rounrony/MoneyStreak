@echo off
cd /d "%~dp0"

if not exist src echo ERROR: no "src" folder found here - run.bat must sit next to src and README.md & pause & exit /b 1

echo Compiling...
if exist out rmdir /s /q out
mkdir out
powershell -NoProfile -ExecutionPolicy Bypass -Command "javac -encoding UTF-8 -d out (Get-ChildItem -Recurse -Filter *.java -Path src).FullName"

echo Running MoneyStreak...
java -cp out moneystreak.Main

pause
