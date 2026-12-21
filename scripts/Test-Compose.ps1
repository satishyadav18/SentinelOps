# Exercise the full platform against a disposable Docker project and database.
param([switch]$Build)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$project = 'sentinelops-test-' + [Guid]::NewGuid().ToString('N')
$testEnv = Join-Path $root ".local/$project.env"
[void][IO.Directory]::CreateDirectory((Split-Path $testEnv))
$credentials = foreach ($name in 'POSTGRES_PASSWORD','ADMIN_TOKEN','VIEWER_TOKEN','INVESTIGATION_KEY') {
    $bytes = New-Object byte[] 32
    $generator = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $generator.GetBytes($bytes) } finally { $generator.Dispose() }
    "$name=$([BitConverter]::ToString($bytes).Replace('-', ''))"
}
[IO.File]::WriteAllLines($testEnv, [string[]]$credentials, [Text.UTF8Encoding]::new($false))
$options = @('--project-name', $project, '--env-file', $testEnv,
    '-f', 'docker-compose.yml', '-f', 'compose.full.yml', '-f', 'compose.test.yml')
$savedEnvironment = @{}
foreach ($entry in $credentials) {
    $name, $value = $entry -split '=', 2
    $savedEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
    [Environment]::SetEnvironmentVariable($name, $value, 'Process')
}
foreach ($name in 'SMOKE_ENV_FILE', 'SMOKE_BASE_URL') {
    $savedEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}

$safeToClean = $false
Push-Location $root
try {
    $configured = docker compose @options config --format json
    if ($LASTEXITCODE -ne 0) { throw 'Cannot validate the test Compose configuration.' }
    $layout = $configured | ConvertFrom-Json
    if ($layout.name -ne $project -or $layout.services.postgres.container_name -or $layout.services.postgres.ports) {
        throw 'The test database must use an unpublished port and its own disposable volume.'
    }
    foreach ($volume in $layout.volumes.PSObject.Properties) {
        if ($volume.Value.external -or $volume.Value.name -ne "${project}_$($volume.Name)") {
            throw 'All test volumes must belong to the disposable project.'
        }
    }
    $safeToClean = $true
    if ($Build) {
        docker compose @options build
        if ($LASTEXITCODE -ne 0) { throw 'Application image build failed.' }
    }
    docker compose @options up -d --no-build --wait --wait-timeout 180
    if ($LASTEXITCODE -ne 0) { throw 'One or more test services failed to start.' }
    $address = docker compose @options port dashboard 8080
    if ($LASTEXITCODE -ne 0 -or $address -notmatch '^127\.0\.0\.1:[0-9]+$') {
        throw 'Could not find the test dashboard port.'
    }
    $env:SMOKE_ENV_FILE = $testEnv
    $env:SMOKE_BASE_URL = "http://$address"
    $deadline = [DateTime]::UtcNow.AddSeconds(60)
    do {
        try {
            $health = Invoke-RestMethod "$env:SMOKE_BASE_URL/actuator/health" -TimeoutSec 3
            if ($health.status -eq 'UP') { break }
        } catch {
            # The HTTP server may still be starting.
        }
        if ([DateTime]::UtcNow -gt $deadline) { throw 'Incident service health check timed out.' }
        Start-Sleep -Seconds 2
    } while ($true)
    node scripts/smoke.mjs
    if ($LASTEXITCODE -ne 0) { throw 'Full-stack smoke test failed.' }

    # Exercise the retry and dead-letter path using an invalid synthetic event.
    $topic = 'sentinelops.investigation.requested.v1'
    $badEvent = "malformed-$project"
    $badEvent | docker compose @options exec -T kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:9092 --topic $topic
    if ($LASTEXITCODE -ne 0) { throw 'Could not submit the dead-letter fixture.' }
    $deadLetter = docker compose @options exec -T kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:9092 --topic "$topic-dlt" --from-beginning --max-messages 1 --timeout-ms 20000
    if ($LASTEXITCODE -ne 0 -or $deadLetter -notcontains $badEvent) {
        throw 'Expected Kafka dead-letter event was missing.'
    }
    Write-Output 'Kafka dead-letter routing passed.'
} catch {
    docker compose @options ps -a
    docker compose @options logs --tail 25 incident-service analyzer dashboard kafka
    throw
} finally {
    # The random, explicitly named project owns only its disposable volumes.
    $cleanupResult = 0
    if ($safeToClean) {
        docker compose @options down --volumes
        $cleanupResult = $LASTEXITCODE
    }
    foreach ($name in $savedEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($name, $savedEnvironment[$name], 'Process')
    }
    Remove-Item -LiteralPath $testEnv -ErrorAction SilentlyContinue
    Pop-Location
    if ($cleanupResult -ne 0) { throw "Test project cleanup failed for $project." }
}
