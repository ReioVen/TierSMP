@echo off
REM Build a fresh TierSMP JAR (clean + package). Run this after every change.
call mvn -q clean package
if %ERRORLEVEL% neq 0 exit /b %ERRORLEVEL%
echo.
echo Built: target\TierSMP-1.0.0.jar
echo Copy to your server plugins folder to use.
