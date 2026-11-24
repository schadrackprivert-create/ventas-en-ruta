param([Parameter(ValueFromRemainingArguments=$true)][string[]]$WranglerArgs)
# Sesión aislada de otros proyectos Cloudflare de este equipo.
$env:XDG_CONFIG_HOME = Join-Path $env:LOCALAPPDATA 'VentasEnRuta\cloudflare'
Push-Location $PSScriptRoot
try {
    & "$PSScriptRoot\node_modules\.bin\wrangler.cmd" @WranglerArgs
    if ($LASTEXITCODE -ne 0) { throw "Wrangler terminó con código $LASTEXITCODE" }
} finally { Pop-Location }
