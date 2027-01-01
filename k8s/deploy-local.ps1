param(
    [string]$ConfigDirectory = $PSScriptRoot
)

$ErrorActionPreference = 'Stop'
$repository = Split-Path -Parent $PSScriptRoot
$configDirectory = (Resolve-Path -LiteralPath $ConfigDirectory).Path

foreach ($file in @('secrets.env', 'tls/tls.crt', 'tls/tls.key', 'tls/ca.crt')) {
    if (-not (Test-Path -LiteralPath (Join-Path $configDirectory $file) -PathType Leaf)) {
        throw "Missing local deployment configuration: $file"
    }
}

& (Join-Path $PSScriptRoot 'start.ps1')

$releaseTag = 'local-' + (Get-Date -Format 'yyyyMMddHHmmss') + '-' + [Guid]::NewGuid().ToString('N').Substring(0, 8)
$serverImage = "tms-server:$releaseTag"
$clientImage = "tms-client:$releaseTag"

# Unique image tags trigger a rollout even during consecutive local builds.
docker build --platform linux/amd64 --tag $serverImage (Join-Path $repository 'server')
if ($LASTEXITCODE -ne 0) { throw 'Could not build the server image.' }

docker build --platform linux/amd64 --tag $clientImage (Join-Path $repository 'client')
if ($LASTEXITCODE -ne 0) { throw 'Could not build the client image.' }

& (Join-Path $PSScriptRoot 'deploy.ps1') -ClientImage $clientImage -ServerImage $serverImage -ConfigDirectory $configDirectory
