$ErrorActionPreference = "Stop"

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$localEnv = Join-Path $PSScriptRoot "local-env.ps1"
if (Test-Path $localEnv) {
  . $localEnv
}

$localJdk = Join-Path $projectRoot "..\jdk-17.0.19+10"

if (Test-Path (Join-Path $localJdk "bin\java.exe")) {
  $env:JAVA_HOME = (Resolve-Path $localJdk).Path
  $env:Path = "$env:JAVA_HOME\bin;$env:Path"
} elseif ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\java.exe"))) {
  $env:Path = "$env:JAVA_HOME\bin;$env:Path"
} elseif (-not (Get-Command java -ErrorAction SilentlyContinue)) {
  throw "JDK 17 was not found. Put jdk-17.0.19+10 next to campus-errand or set JAVA_HOME."
}

Set-Location "$projectRoot\backend"
mvn spring-boot:run
