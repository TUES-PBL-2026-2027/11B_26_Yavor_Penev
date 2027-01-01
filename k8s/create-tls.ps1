$ErrorActionPreference = 'Stop'

$tlsDirectory = Join-Path $PSScriptRoot 'tls'
$caCertificate = Join-Path $tlsDirectory 'ca.crt'
$caTrustCertificate = Join-Path $tlsDirectory 'ca.cer'
$caKey = Join-Path $tlsDirectory 'ca.key'
$certificate = Join-Path $tlsDirectory 'tls.crt'
$privateKey = Join-Path $tlsDirectory 'tls.key'
$request = Join-Path $tlsDirectory 'tls.csr'

New-Item -ItemType Directory -Path $tlsDirectory -Force | Out-Null

$existing = @($caCertificate, $caKey, $certificate, $privateKey) | Where-Object { Test-Path -LiteralPath $_ }
if ($existing.Count -gt 0 -and $existing.Count -ne 4) {
    throw 'The TLS directory contains incomplete certificates. Move the existing files before generating new ones.'
}

if ($existing.Count -eq 0) {
    openssl req -x509 -newkey rsa:3072 -nodes -sha256 -days 730 `
        -keyout $caKey -out $caCertificate -subj '/CN=TMS Local Development CA' `
        -addext 'basicConstraints=critical,CA:TRUE,pathlen:0' `
        -addext 'keyUsage=critical,keyCertSign,cRLSign'
    if ($LASTEXITCODE -ne 0) { throw 'Could not generate the local certificate authority.' }

    openssl req -new -newkey rsa:2048 -nodes -sha256 `
        -keyout $privateKey -out $request -subj '/CN=localhost' `
        -addext 'subjectAltName=DNS:localhost,IP:127.0.0.1' `
        -addext 'basicConstraints=critical,CA:FALSE' `
        -addext 'keyUsage=critical,digitalSignature,keyEncipherment' `
        -addext 'extendedKeyUsage=serverAuth'
    if ($LASTEXITCODE -ne 0) { throw 'Could not generate the server certificate request.' }

    openssl x509 -req -in $request -CA $caCertificate -CAkey $caKey `
        -CAcreateserial -out $certificate -days 365 -sha256 -copy_extensions copy
    if ($LASTEXITCODE -ne 0) { throw 'Could not sign the local server certificate.' }
}

openssl verify -CAfile $caCertificate -verify_hostname localhost $certificate
if ($LASTEXITCODE -ne 0) { throw 'The server certificate verification failed.' }

openssl x509 -in $caCertificate -outform DER -out $caTrustCertificate
if ($LASTEXITCODE -ne 0) { throw 'Could not export the public CA certificate.' }
