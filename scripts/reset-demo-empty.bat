@echo off
setlocal

set "ROOT=%~dp0.."
set "SQL_FILE=%ROOT%\database\reset-demo-empty.sql"

echo [INFO] This will clear all demo business data and keep demo accounts.
echo [INFO] Target SQL: %SQL_FILE%
echo.
mysql -uroot -p campus_errand < "%SQL_FILE%"

if errorlevel 1 (
  echo [ERROR] Reset failed.
  exit /b 1
)

echo [INFO] Reset completed.
exit /b 0
