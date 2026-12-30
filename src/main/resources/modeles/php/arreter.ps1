# Généré par FluxFlow. N'arrête que ce que lancer.bat a démarré.
$ErrorActionPreference = 'Stop'
$racine = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $racine
$c = Get-Content -LiteralPath 'devflow.json' -Raw -Encoding UTF8 | ConvertFrom-Json
$etat = Join-Path $racine $c.etat

try {
    $fichier = Join-Path $etat 'serveur.txt'
    if (Test-Path $fichier) {
        $id, $port = Get-Content $fichier
        $p = Get-CimInstance Win32_Process -Filter "ProcessId=$([int]$id)"
        # Le numéro a pu être repris par un autre programme : on vérifie sa commande.
        $marque = if ($c.serveur -ne 'php') { "*-Ddevflow.port=$port *" } else { "*127.0.0.1:$port*$(Split-Path -Leaf $c.routeur)*" }
        if ($p -and $p.CommandLine -like $marque) {
            Stop-Process -Id $id -Force
            Write-Host 'Serveur web arrêté.'
        }
        Remove-Item $fichier
    } else {
        Write-Host "Le serveur web n'a pas été démarré par ce projet."
    }

    $fiche = Join-Path $etat 'front.txt'
    if (Test-Path $fiche) {
        $id, $port = Get-Content $fiche
        $p = Get-CimInstance Win32_Process -Filter "ProcessId=$([int]$id)"
        if ($p -and $p.CommandLine -like "*vite.js*--port $port*") {
            & taskkill.exe /PID $id /T /F | Out-Null
            Write-Host 'Serveur Vue/React arrêté.'
        }
        Remove-Item $fiche
    }

    $marque = Join-Path $etat 'mariadb.demarre'
    if (Test-Path $marque) {
        $admin = Join-Path (Split-Path -Parent $c.mysql) 'mysqladmin.exe'
        $options = @('--protocol=TCP', '--host=127.0.0.1', "--port=$($c.portBase)", "--user=$($c.utilisateur)")
        if ($c.motDePasseRequis) { $options += '-p' }
        & $admin @options shutdown
        if ($LASTEXITCODE -ne 0) { throw "MariaDB n'a pas pu être arrêté." }
        Remove-Item $marque
        Write-Host 'MariaDB arrêté.'
    }
} catch {
    Write-Host "Erreur : $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}
