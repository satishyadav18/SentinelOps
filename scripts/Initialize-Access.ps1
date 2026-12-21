$ErrorActionPreference = 'Stop'
$path = Join-Path $PSScriptRoot '../.env'
if (!(Test-Path -LiteralPath $path)) { throw 'Configure the local .env database setting first.' }
$values = [IO.File]::ReadAllText($path)
foreach ($name in @('ADMIN_TOKEN','VIEWER_TOKEN','INVESTIGATION_KEY')) {
    if ($values -notmatch "(?m)^$name=") {
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        $rng.GetBytes($bytes)
        $rng.Dispose()
        $token = [BitConverter]::ToString($bytes).Replace('-', '')
        $values = $values.TrimEnd() + [Environment]::NewLine + "$name=$token" + [Environment]::NewLine
    }
}
[IO.File]::WriteAllText($path, $values, [Text.UTF8Encoding]::new($false))
Write-Output 'Local access configured. Open .env privately to retrieve the admin or viewer token.'
