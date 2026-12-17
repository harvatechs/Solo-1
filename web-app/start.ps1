# Launches the Solo-1 White-Label Studio production server (FastAPI + built React M3 frontend)
$ErrorActionPreference = "Stop"
$WebAppRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$BackendDir = Join-Path $WebAppRoot "backend"
$FrontendDir = Join-Path $WebAppRoot "frontend"

if (-not (Test-Path (Join-Path $FrontendDir "dist"))) {
    Write-Host "Building frontend production bundle..."
    Push-Location $FrontendDir
    npm run build
    Pop-Location
}

Write-Host "Starting Solo-1 White-Label Studio at http://127.0.0.1:8000"
Push-Location $BackendDir
python -m uvicorn main:app --host 127.0.0.1 --port 8000
Pop-Location
