$ErrorActionPreference = 'Stop'

$dockerOS = docker info --format '{{.OSType}}'
if ($LASTEXITCODE -ne 0) { throw 'Start Docker Desktop before starting the cluster.' }
if ($dockerOS -ne 'linux') { throw 'Switch Docker Desktop to Linux containers.' }

$clusters = @(kind get clusters)
if ($LASTEXITCODE -ne 0) { throw 'Could not list kind clusters.' }

if ($clusters -notcontains 'tms') {
    kind create cluster --name tms --config (Join-Path $PSScriptRoot 'kind.yaml') --wait 120s
    if ($LASTEXITCODE -ne 0) { throw 'Could not create the tms cluster.' }
} else {
    $nodes = @(kind get nodes --name tms)
    if ($LASTEXITCODE -ne 0 -or $nodes.Count -eq 0) { throw 'Could not find the tms cluster nodes.' }

    foreach ($node in $nodes) {
        $running = docker inspect --format '{{.State.Running}}' $node
        if ($LASTEXITCODE -ne 0) { throw "Could not inspect cluster node $node." }
        if ($running -ne 'true') {
            docker start $node
            if ($LASTEXITCODE -ne 0) { throw "Could not start cluster node $node." }
        }
    }
}

kind export kubeconfig --name tms
if ($LASTEXITCODE -ne 0) { throw 'Could not export the tms cluster kubeconfig.' }

$ready = $false
for ($attempt = 0; $attempt -lt 30; $attempt++) {
    try {
        kubectl --context kind-tms get nodes --request-timeout=5s 2>$null | Out-Null
        $ready = $LASTEXITCODE -eq 0
    } catch {
        $ready = $false
    }
    if ($ready) { break }
    Start-Sleep -Seconds 2
}
if (-not $ready) { throw 'The Kubernetes API did not become available.' }

kubectl --context kind-tms wait --for=condition=Ready nodes --all --timeout=180s
if ($LASTEXITCODE -ne 0) { throw 'The Kubernetes nodes did not become ready.' }

kubectl --context kind-tms get nodes
if ($LASTEXITCODE -ne 0) { throw 'Could not retrieve the cluster nodes.' }
