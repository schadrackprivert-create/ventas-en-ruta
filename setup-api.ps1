$ErrorActionPreference = 'Stop'
$taskPython = Join-Path $PSScriptRoot '.venv\Scripts\python.exe'
if (!(Test-Path $taskPython)) {
    $taskBundled = Join-Path $env:USERPROFILE '.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe'
    if (Test-Path $taskBundled) { & $taskBundled -m venv (Join-Path $PSScriptRoot '.venv') }
    elseif (Get-Command py -ErrorAction SilentlyContinue) { py -3 -m venv (Join-Path $PSScriptRoot '.venv') }
    else { python -m venv (Join-Path $PSScriptRoot '.venv') }
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear el entorno Python' }
}
& $taskPython -m pip install -r (Join-Path $PSScriptRoot 'backend\requirements-lock.txt')
if ($LASTEXITCODE -ne 0) { throw 'No se pudieron instalar las dependencias' }
