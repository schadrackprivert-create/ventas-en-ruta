param([string]$JavaHome = 'C:\Program Files\Java\jdk-17.0.18', [string]$ApiUrl = 'https://ventas-en-ruta-api.ventas-en-ruta-api.workers.dev/')
$ErrorActionPreference = 'Stop'
$taskSigningDir = Join-Path $env:LOCALAPPDATA 'VentasEnRuta\signing'
$taskStore = Join-Path $taskSigningDir 'ventas-en-ruta.p12'
$taskSecret = Join-Path $taskSigningDir 'credentials.json'
$taskOldJava = $env:JAVA_HOME
$taskOldStore = $env:VENTAS_RELEASE_STORE
$taskOldPassword = $env:VENTAS_RELEASE_PASSWORD
try {
    if (!(Test-Path -LiteralPath $taskStore) -or !(Test-Path -LiteralPath $taskSecret)) {
        throw 'Falta la firma original. Restaura ventas-en-ruta.p12 y credentials.json desde un respaldo privado. No se generará una clave sustituta.'
    }
    if (!(Test-Path -LiteralPath (Join-Path $JavaHome 'bin\keytool.exe'))) { throw 'No se encontro JDK 17. Indica -JavaHome.' }
    New-Item -ItemType Directory -Force -Path $taskSigningDir | Out-Null
    $taskSid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    & icacls.exe $taskSigningDir /inheritance:r /grant:r "*${taskSid}:(OI)(CI)F" '*S-1-5-18:(OI)(CI)F' | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo proteger la carpeta de firma.' }
    if ((Test-Path -LiteralPath $taskStore) -and !(Test-Path -LiteralPath $taskSecret)) {
        throw 'Existe una clave, pero falta credentials.json. Restaura su respaldo; no se reemplazara la clave.'
    }
    if (!(Test-Path -LiteralPath $taskSecret)) {
        $taskBytes = New-Object byte[] 32
        $taskRng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $taskRng.GetBytes($taskBytes) } finally { $taskRng.Dispose() }
        $taskPassword = [Convert]::ToBase64String($taskBytes)
        @{password=$taskPassword;alias='ventas-en-ruta'} | ConvertTo-Json | Set-Content -LiteralPath $taskSecret -Encoding UTF8
    }
    $taskCredentials = Get-Content -LiteralPath $taskSecret -Raw | ConvertFrom-Json
    $env:JAVA_HOME = $JavaHome
    $env:VENTAS_RELEASE_STORE = $taskStore
    $env:VENTAS_RELEASE_PASSWORD = $taskCredentials.password
    $taskCertificatePem = (& (Join-Path $JavaHome 'bin\keytool.exe') -exportcert -rfc -keystore $taskStore -alias ventas-en-ruta -storepass:env VENTAS_RELEASE_PASSWORD) -join "`n"
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo verificar la firma original.' }
    $taskCertificate = [System.Security.Cryptography.X509Certificates.X509Certificate2]::CreateFromPem($taskCertificatePem)
    try {
        if ($taskCertificate.GetCertHashString([System.Security.Cryptography.HashAlgorithmName]::SHA256) -ne '61908E8924209D99755D8F099F9D8E52C284D99A1A71FB5D4B98AF44E90088DB') {
            throw 'La clave no es la original de Ventas en Ruta. Se bloqueó la compilación para evitar una actualización incompatible.'
        }
    } finally { $taskCertificate.Dispose() }
    if (!(Test-Path -LiteralPath $taskStore)) {
        & (Join-Path $JavaHome 'bin\keytool.exe') -genkeypair -keystore $taskStore -storetype PKCS12 -alias ventas-en-ruta -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Ventas en Ruta, OU=Proyecto academico, O=Ventas en Ruta, C=CL' -storepass:env VENTAS_RELEASE_PASSWORD -keypass:env VENTAS_RELEASE_PASSWORD
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear la clave de firma.' }
    }
    Push-Location $PSScriptRoot
    try {
        & .\gradlew.bat --no-daemon --max-workers=2 assembleRelease "-PventasApiUrl=$ApiUrl" --console=plain
        if ($LASTEXITCODE -ne 0) { throw 'Fallo la compilacion release.' }
    } finally { Pop-Location }
    Write-Output 'APK firmado: app\build\outputs\apk\release\app-release.apk'
    Write-Output "Conserva un respaldo privado de la clave y credentials.json en: $taskSigningDir"
} finally {
    $env:JAVA_HOME = $taskOldJava
    $env:VENTAS_RELEASE_STORE = $taskOldStore
    $env:VENTAS_RELEASE_PASSWORD = $taskOldPassword
}
