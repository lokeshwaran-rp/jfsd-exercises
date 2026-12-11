@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
dir /s /b src\*.java > sources.txt
javac --release 17 -encoding UTF-8 -d out @sources.txt
if errorlevel 1 (
    del sources.txt
    exit /b 1
)
del sources.txt
echo === Running SelfCheck ===
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out com.ridehailing.check.SelfCheck
if errorlevel 1 exit /b 1
echo === Running ChennaiRideApp ===
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out com.ridehailing.app.ChennaiRideApp %*
