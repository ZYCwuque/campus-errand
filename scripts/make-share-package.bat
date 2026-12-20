@echo off
setlocal

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0make-share-package.ps1" %*

echo.
pause
