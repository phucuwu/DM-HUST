# Replaces EVERYTHING in the staging database (Heroku app dm-hust) with the demo data.
# Needs: Heroku CLI signed in with access to dm-hust, and Docker Desktop running.
# A backup is taken first. The load is one transaction: if it fails, nothing changes.
$ErrorActionPreference = 'Stop'
$app = 'dm-hust'
heroku pg:backups:capture --app $app
if ($LASTEXITCODE) { throw 'Backup failed, stopped. Nothing was changed.' }
$url = (heroku config:get DATABASE_URL --app $app).Trim()
if (-not $url) { throw 'No DATABASE_URL. Check your access to dm-hust.' }
docker run --rm -v "${PSScriptRoot}:/d:ro" postgres:17 pg_restore --clean --if-exists --no-owner --no-acl --no-comments --single-transaction -L /d/dms-demo.list -d $url /d/dms-demo.dump
if ($LASTEXITCODE) { throw 'Load failed. The old data is still there.' }
heroku restart --app $app
Write-Host 'Done. Wait about a minute, then sign in with the accounts in tai-khoan-demo.txt.'
