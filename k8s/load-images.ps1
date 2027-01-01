param(
    [string[]]$ApplicationImages = @('tms-client:local', 'tms-server:local')
)

$ErrorActionPreference = 'Stop'

foreach ($image in @('postgres:18-alpine', 'busybox:1.37')) {
    try {
        docker image inspect $image 2>$null | Out-Null
        $available = $LASTEXITCODE -eq 0
    } catch {
        $available = $false
    }
    if (-not $available) {
        docker pull $image
        if ($LASTEXITCODE -ne 0) { throw "Could not pull image $image." }
    }
}

$archive = Join-Path ([System.IO.Path]::GetTempPath()) ('tms-images-' + [Guid]::NewGuid().ToString('N') + '.tar')

try {
    # Export only the platform used by the local kind node.
    docker image save --platform linux/amd64 --output $archive @ApplicationImages postgres:18-alpine busybox:1.37
    if ($LASTEXITCODE -ne 0) { throw 'Image export failed. Build the client and server Docker images first.' }

    kind load image-archive $archive --name tms
    if ($LASTEXITCODE -ne 0) { throw 'Could not import images into the tms cluster.' }
} finally {
    if (Test-Path -LiteralPath $archive) {
        Remove-Item -LiteralPath $archive
    }
}
