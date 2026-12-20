@echo off
setlocal

set "PROJECT_ROOT=%~dp0.."
if exist "%~dp0local-env.bat" call "%~dp0local-env.bat"

set "LOCAL_JDK=%PROJECT_ROOT%\..\jdk-17.0.19+10"

if exist "%LOCAL_JDK%\bin\java.exe" (
  set "JAVA_HOME=%LOCAL_JDK%"
  set "PATH=%JAVA_HOME%\bin;%PATH%"
) else if defined JAVA_HOME (
  if exist "%JAVA_HOME%\bin\java.exe" set "PATH=%JAVA_HOME%\bin;%PATH%"
)

where java >nul 2>nul
if errorlevel 1 (
  echo [ERROR] JDK 17 was not found. Put jdk-17.0.19+10 next to campus-errand or set JAVA_HOME.
  pause
  exit /b 1
)

cd /d "%PROJECT_ROOT%\backend"
call mvn spring-boot:run

pause
