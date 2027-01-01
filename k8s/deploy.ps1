param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^[a-z0-9][a-z0-9._/-]*:[a-zA-Z0-9_][a-zA-Z0-9._-]{0,127}$')]
    [string]$ClientImage,

    [Parameter(Mandatory = $true)]
    [ValidatePattern('^[a-z0-9][a-z0-9._/-]*:[a-zA-Z0-9_][a-zA-Z0-9._-]{0,127}$')]
    [string]$ServerImage,

    [Parameter(Mandatory = $true)]
    [string]$ConfigDirectory
)

$ErrorActionPreference = 'Stop'

$configDirectory = (Resolve-Path -LiteralPath $ConfigDirectory).Path
$requiredFiles = @('secrets.env', 'tls/tls.crt', 'tls/tls.key', 'tls/ca.crt')
foreach ($file in $requiredFiles) {
    if (-not (Test-Path -LiteralPath (Join-Path $configDirectory $file) -PathType Leaf)) {
        throw "Missing local deployment configuration: $file"
    }
}

$secretValues = @{}
foreach ($line in (Get-Content -LiteralPath (Join-Path $configDirectory 'secrets.env'))) {
    if ($line -match '^\s*([^#=\s]+)=(.*)$') {
        $secretValues[$Matches[1]] = $Matches[2]
    }
}
foreach ($key in @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'JWT_SECRET_KEY', 'MAIL_USERNAME', 'MAIL_PASSWORD')) {
    if ([string]::IsNullOrWhiteSpace($secretValues[$key])) {
        throw "Set $key in secrets.env before deploying."
    }
}
try {
    $jwtKeyLength = [Convert]::FromBase64String($secretValues['JWT_SECRET_KEY']).Length
} catch {
    throw 'JWT_SECRET_KEY must be a Base64-encoded key.'
}
if ($jwtKeyLength -lt 32) { throw 'JWT_SECRET_KEY must contain at least 32 random bytes.' }

kubectl --context kind-tms get nodes
if ($LASTEXITCODE -ne 0) { throw 'The local tms Kubernetes cluster is unavailable.' }

$tempRoot = (Resolve-Path -LiteralPath ([System.IO.Path]::GetTempPath())).Path
$deploymentDirectory = Join-Path $tempRoot ('tms-deploy-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $deploymentDirectory | Out-Null

try {
    Copy-Item -Path (Join-Path $PSScriptRoot '*.yaml') -Destination $deploymentDirectory
    New-Item -ItemType Directory -Path (Join-Path $deploymentDirectory 'tls') | Out-Null
    foreach ($file in $requiredFiles) {
        Copy-Item -LiteralPath (Join-Path $configDirectory $file) -Destination (Join-Path $deploymentDirectory $file)
    }

    $clientName, $clientTag = $ClientImage.Split(':')
    $serverName, $serverTag = $ServerImage.Split(':')

    # Render the release images without changing the local development manifests.
    $releaseImages = @"

images:
  - name: tms-client
    newName: $clientName
    newTag: "$clientTag"
  - name: tms-server
    newName: $serverName
    newTag: "$serverTag"
"@
    Add-Content -LiteralPath (Join-Path $deploymentDirectory 'kustomization.yaml') -Value $releaseImages -Encoding UTF8

    & (Join-Path $PSScriptRoot 'load-images.ps1') -ApplicationImages @($ClientImage, $ServerImage)

    kubectl --context kind-tms apply -k $deploymentDirectory
    if ($LASTEXITCODE -ne 0) { throw 'Could not apply the Kubernetes manifests.' }

    kubectl --context kind-tms -n tms rollout status statefulset/database --timeout=300s
    if ($LASTEXITCODE -ne 0) { throw 'The database did not become ready.' }

    foreach ($deployment in @('server', 'client')) {
        kubectl --context kind-tms -n tms rollout status "deployment/$deployment" --timeout=300s
        if ($LASTEXITCODE -ne 0) { throw "The $deployment deployment did not become ready." }
    }

    $deployedClient = kubectl --context kind-tms -n tms get deployment client -o 'jsonpath={.spec.template.spec.containers[0].image}'
    if ($LASTEXITCODE -ne 0 -or $deployedClient -ne $ClientImage) { throw 'The client release image was not deployed.' }

    $deployedServer = kubectl --context kind-tms -n tms get deployment server -o 'jsonpath={.spec.template.spec.containers[0].image}'
    if ($LASTEXITCODE -ne 0 -or $deployedServer -ne $ServerImage) { throw 'The server release image was not deployed.' }

    curl.exe --fail --silent --show-error --ssl-no-revoke --cacert (Join-Path $deploymentDirectory 'tls/ca.crt') --retry 5 --retry-delay 2 --retry-connrefused --max-time 15 --output NUL https://localhost:8443/health
    if ($LASTEXITCODE -ne 0) { throw 'The HTTPS gateway health check failed.' }

    curl.exe --fail --silent --show-error --ssl-no-revoke --cacert (Join-Path $deploymentDirectory 'tls/ca.crt') --retry 5 --retry-delay 2 --retry-connrefused --max-time 15 --output NUL https://localhost:8443/api/v1/auth/csrf
    if ($LASTEXITCODE -ne 0) { throw 'The API health check failed.' }

    kubectl --context kind-tms -n tms get pods,services,pvc
    if ($LASTEXITCODE -ne 0) { throw 'Could not retrieve the deployed resources.' }
} finally {
    if (Test-Path -LiteralPath $deploymentDirectory) {
        $resolvedDirectory = (Resolve-Path -LiteralPath $deploymentDirectory).Path
        if ((Split-Path -Parent $resolvedDirectory) -eq $tempRoot.TrimEnd('\')) {
            Remove-Item -LiteralPath $resolvedDirectory -Recurse -Force
        } else {
            throw 'The temporary deployment directory is outside the expected location.'
        }
    }
}
