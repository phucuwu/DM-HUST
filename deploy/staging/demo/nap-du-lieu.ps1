# Loads the demo data into its own database (dms_demo). Your current "dms" database is not touched.
# Run from anywhere:  .\nap-du-lieu.ps1 -Repo D:\path\to\DM-HUST
param([Parameter(Mandatory = $true)][string]$Repo, [switch]$LamLai)
$ErrorActionPreference = 'Stop'
$dump = Join-Path $PSScriptRoot 'dms-demo.dump'
Push-Location (Join-Path $Repo 'backend')
try {
  docker compose up -d --wait
  if ($LASTEXITCODE) { throw 'Could not start PostgreSQL. Is Docker Desktop running?' }
  $box = (docker compose ps -q postgres).Trim()
  for ($i = 0; $i -lt 30; $i++) {
    docker exec $box sh -c 'pg_isready -q -h 127.0.0.1 -U $POSTGRES_USER'
    if (-not $LASTEXITCODE) { break }
    Start-Sleep 1
  }
  $has = @(docker exec $box sh -c 'psql -U $POSTGRES_USER -d postgres -At -l') -match '^dms_demo\|'
  if ($has -and -not $LamLai) { throw 'dms_demo already exists. Add -LamLai to replace it with a fresh copy (stop the backend first).' }
  if ($has) {
    docker exec $box sh -c 'dropdb -U $POSTGRES_USER dms_demo'
    if ($LASTEXITCODE) { throw 'Could not replace dms_demo. Stop the backend first.' }
  }
  docker cp $dump "${box}:/tmp/dms-demo.dump"
  docker exec $box sh -c 'createdb -U $POSTGRES_USER dms_demo && pg_restore -U $POSTGRES_USER -d dms_demo --no-owner --no-privileges --exit-on-error /tmp/dms-demo.dump'
  if ($LASTEXITCODE) { throw 'Restore failed.' }
  $port = (docker compose port postgres 5432).Split(':')[-1].Trim()
  Write-Host ''
  Write-Host 'Done. Start the backend with these two lines (in the backend folder):'
  Write-Host "  `$env:DB_URL = 'jdbc:postgresql://127.0.0.1:$port/dms_demo'"
  Write-Host '  .\mvnw spring-boot:run "-Dspring-boot.run.profiles=local"'
} finally { Pop-Location }
