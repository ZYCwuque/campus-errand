param(
  [string]$HostName = $(if ($env:DB_HOST) { $env:DB_HOST } else { "localhost" }),
  [int]$Port = $(if ($env:DB_PORT) { [int]$env:DB_PORT } else { 3306 }),
  [string]$Database = $(if ($env:DB_NAME) { $env:DB_NAME } else { "campus_errand" }),
  [string]$User = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "root" }),
  [switch]$NoWriteLocalEnv
)

$ErrorActionPreference = "Stop"

if ($Database -notmatch '^[A-Za-z0-9_]+$') {
  throw "Database name can only contain letters, numbers, and underscores."
}

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$sqlFile = Join-Path $projectRoot "database\init.sql"

if (-not (Test-Path $sqlFile)) {
  throw "Cannot find database init script: $sqlFile"
}

if (-not (Get-Command mysql -ErrorAction SilentlyContinue)) {
  throw "Cannot find mysql command. Please install MySQL 8 and make sure mysql is in PATH."
}

Write-Host "[INFO] Project root: $projectRoot"
Write-Host "[INFO] SQL file: $sqlFile"
Write-Host "[INFO] Target database: $Database"
Write-Host "[INFO] MySQL user: $User@$HostName`:$Port"
Write-Host ""
Write-Host "This will DROP and recreate database '$Database'." -ForegroundColor Yellow

$securePassword = Read-Host "Enter MySQL password for user '$User'" -AsSecureString
$passwordPtr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
$password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPtr)
[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPtr)

$oldMysqlPwd = $env:MYSQL_PWD
$env:MYSQL_PWD = $password

try {
  $createSql = "DROP DATABASE IF EXISTS ``$Database``; CREATE DATABASE ``$Database`` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
  & mysql -h $HostName -P $Port -u $User --default-character-set=utf8mb4 -e $createSql
  if ($LASTEXITCODE -ne 0) {
    throw "Failed to recreate database '$Database'."
  }

  Get-Content -Path $sqlFile -Raw -Encoding UTF8 | & mysql -h $HostName -P $Port -u $User --default-character-set=utf8mb4 $Database
  if ($LASTEXITCODE -ne 0) {
    throw "Failed to import $sqlFile."
  }

  if (-not $NoWriteLocalEnv) {
    $batEnv = Join-Path $PSScriptRoot "local-env.bat"
    $psEnv = Join-Path $PSScriptRoot "local-env.ps1"
    $escapedPsPassword = $password.Replace("'", "''")

    @(
      "@echo off",
      "set `"DB_HOST=$HostName`"",
      "set `"DB_PORT=$Port`"",
      "set `"DB_NAME=$Database`"",
      "set `"DB_USERNAME=$User`"",
      "set `"DB_PASSWORD=$password`""
    ) | Set-Content -Path $batEnv -Encoding ASCII

    @(
      "`$env:DB_HOST='$HostName'",
      "`$env:DB_PORT='$Port'",
      "`$env:DB_NAME='$Database'",
      "`$env:DB_USERNAME='$User'",
      "`$env:DB_PASSWORD='$escapedPsPassword'"
    ) | Set-Content -Path $psEnv -Encoding UTF8

    Write-Host "[INFO] Local backend database config saved:"
    Write-Host "       $batEnv"
    Write-Host "       $psEnv"
    Write-Host "       Do not send these two local-env files to others if they contain your password." -ForegroundColor Yellow
  }

  Write-Host "[INFO] Database initialization completed." -ForegroundColor Green
  Write-Host "[INFO] Demo accounts: student / 123456, runner / 123456, admin / 123456"
} finally {
  if ($null -eq $oldMysqlPwd) {
    Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
  } else {
    $env:MYSQL_PWD = $oldMysqlPwd
  }
}
