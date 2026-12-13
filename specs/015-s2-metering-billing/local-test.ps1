param(
  [ValidateSet('Unit', 'Finance', 'Backend')]
  [string]$Mode = 'Finance',
  [string]$JdkHome = $env:JAVA_HOME
)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
if (-not $JdkHome) {
  $candidate = Join-Path $env:USERPROFILE '.jdks/azul-21.0.11-1'
  if (Test-Path (Join-Path $candidate 'bin/java.exe')) { $JdkHome = $candidate }
}
if (-not $JdkHome -or -not (Test-Path (Join-Path $JdkHome 'bin/java.exe'))) {
  throw 'Set JAVA_HOME or pass -JdkHome pointing to JDK 21.'
}
$env:JAVA_HOME = $JdkHome
$env:PATH = (Join-Path $JdkHome 'bin') + ';' + $env:PATH
& java -version
if ($LASTEXITCODE -ne 0) { throw 'Java check failed.' }
if ($Mode -ne 'Unit') {
  if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    $dockerBins = @(
      (Join-Path $env:LOCALAPPDATA 'Programs/DockerDesktop/resources/bin'),
      'C:/Program Files/Docker/Docker/resources/bin'
    )
    foreach ($dockerBin in $dockerBins) {
      if (Test-Path (Join-Path $dockerBin 'docker.exe')) {
        $env:PATH = $dockerBin + ';' + $env:PATH
        break
      }
    }
  }
  if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw 'Install and start Docker Desktop (Linux containers).' }
  & docker info --format '{{.OSType}}'
  if ($LASTEXITCODE -ne 0) { throw 'Docker daemon is unavailable. Start Docker Desktop.' }
}
Push-Location (Join-Path $repo 'backend')
try {
  & ./mvnw.cmd -B spotless:apply
  if ($LASTEXITCODE -ne 0) { throw 'Formatting failed.' }
  switch ($Mode) {
    'Unit' { & ./mvnw.cmd -B test spotbugs:check }
    'Finance' { & ./mvnw.cmd -B test-compile failsafe:integration-test failsafe:verify '-Dit.test=vn.edu.hust.dmhust.modules.finance.**.*IT' }
    'Backend' { & ./mvnw.cmd -B verify '-Dit.test=*IT,!ContainerImageIT' }
  }
  if ($LASTEXITCODE -ne 0) { throw "Maven $Mode verification failed. Inspect target/surefire-reports and target/failsafe-reports." }
} finally { Pop-Location }
Push-Location $repo
try {
  & python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict
  if ($LASTEXITCODE -ne 0) { throw 'Strict trace validation failed.' }
} finally { Pop-Location }
Write-Host "PASS: $Mode checks only. This does not certify GitHub CI, container image scans or complete F15 delivery."
exit 0
