param([int]$Port = 8000, [switch]$Demo)
$ErrorActionPreference = 'Stop'
$bundledPython = Join-Path $env:USERPROFILE '.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe'
$taskPython = Join-Path $PSScriptRoot '.venv\Scripts\python.exe'
$taskArgs = @((Join-Path $PSScriptRoot 'backend\server.py'), '--port', $Port)
if ($Demo) { $taskArgs += '--demo' }
if (Test-Path -LiteralPath $taskPython) {
    & $taskPython @taskArgs
} elseif (!$Demo) {
    throw 'Ejecuta primero .\setup-api.ps1 para instalar el verificador Firebase.'
} elseif (Test-Path -LiteralPath $bundledPython) {
    & $bundledPython @taskArgs
} elseif (Get-Command py -ErrorAction SilentlyContinue) {
    py -3 @taskArgs
} else {
    python @taskArgs
}
exit $LASTEXITCODE
