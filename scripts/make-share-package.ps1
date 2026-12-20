param(
  [string]$Output
)

$ErrorActionPreference = "Stop"

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$projectName = Split-Path $projectRoot -Leaf
$parent = Split-Path $projectRoot -Parent

if (-not $Output) {
  $Output = Join-Path $parent "$projectName-share.zip"
}

$tempRoot = Join-Path ([System.IO.Path]::GetTempPath()) ("campus-errand-share-" + [Guid]::NewGuid().ToString("N"))
$stageRoot = Join-Path $tempRoot $projectName

Write-Host "[INFO] Project root: $projectRoot"
Write-Host "[INFO] Output zip: $Output"

try {
  New-Item -ItemType Directory -Path $stageRoot -Force | Out-Null

  $excludeRelative = @(
    "frontend\node_modules",
    "frontend\dist",
    "frontend\.env",
    "backend\target",
    "backend\uploads",
    "miniprogram\node_modules",
    "miniprogram\dist",
    "miniprogram\unpackage",
    "miniprogram\.env",
    "miniprogram\.claude",
    "scripts\local-env.bat",
    "scripts\local-env.ps1",
    ".env",
    ".claude",
    "baogao",
    "演示用图",
    ".github\modernize",
    ".git",
    ".idea",
    ".vscode",
    "tools"
  )

  Get-ChildItem -Path $projectRoot -Force | ForEach-Object {
    $name = $_.Name
    $relative = $name
    if ($excludeRelative -contains $relative) {
      return
    }
    if ($name -match '\.(log|msi|zip)$') {
      return
    }
    Copy-Item -Path $_.FullName -Destination (Join-Path $stageRoot $name) -Recurse -Force
  }

  foreach ($relative in $excludeRelative) {
    $target = Join-Path $stageRoot $relative
    if (Test-Path $target) {
      Remove-Item -LiteralPath $target -Recurse -Force
    }
  }

  Get-ChildItem -Path $stageRoot -Recurse -Force -File | Where-Object {
    $_.Name -match '^\.env(\..+)?$' -and $_.Name -ne '.env.example' -or $_.Extension -in @('.log', '.msi')
  } | Remove-Item -Force -ErrorAction SilentlyContinue

  if (Test-Path $Output) {
    Remove-Item -LiteralPath $Output -Force
  }

  Compress-Archive -Path $stageRoot -DestinationPath $Output -Force
  Write-Host "[INFO] Share package created successfully." -ForegroundColor Green
  Write-Host "[INFO] Send this file to your classmate: $Output"
} finally {
  if (Test-Path $tempRoot) {
    Remove-Item -LiteralPath $tempRoot -Recurse -Force
  }
}
