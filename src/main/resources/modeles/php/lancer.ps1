# Généré par FluxFlow. Les chemins et les ports sont dans devflow.json.
$ErrorActionPreference = 'Stop'
$racine = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $racine
$c = Get-Content -LiteralPath 'devflow.json' -Raw -Encoding UTF8 | ConvertFrom-Json
$etat = Join-Path $racine $c.etat
New-Item -ItemType Directory -Force $etat | Out-Null
$silencieux = $env:DEVFLOW_SILENCIEUX -eq '1'

function Test-Port($port) {
    try { (New-Object Net.Sockets.TcpClient('127.0.0.1', $port)).Close(); return $true } catch { return $false }
}

function Wait-Port($port) {
    foreach ($i in 1..120) {
        if (Test-Port $port) { return $true }
        Start-Sleep -Milliseconds 500
    }
    return $false
}

function Open-Projet($url) {
    if ($c.front) { $url = Start-Front $url }
    Write-Host "Projet disponible sur $url"
    if ($silencieux) { return }
    Start-Process $url
    if ($c.vscode -and (Test-Path -LiteralPath $c.vscode)) { & $c.vscode $racine }
}

# Vue ou React : un second serveur (Vite) qui relaie /api vers PHP.
function Start-Front($api) {
    $fiche = Join-Path $etat 'front.txt'
    if (Test-Path $fiche) {
        $id, $port = Get-Content $fiche
        $p = Get-CimInstance Win32_Process -Filter "ProcessId=$([int]$id)"
        if ($p -and $p.CommandLine -like "*vite.js*--port $port*") { return "http://127.0.0.1:$port/" }
        Remove-Item $fiche
    }
    $dossier = Join-Path $racine 'frontend'
    if (-not (Test-Path (Join-Path $dossier 'node_modules\vite'))) { throw 'Lancez « npm install » dans le dossier frontend.' }
    $port = [int]$c.portFront
    while (Test-Port $port) { $port++ }
    $env:DEVFLOW_API = $api.TrimEnd('/')
    $vite = Start-Process -FilePath $c.node -PassThru -WindowStyle Hidden -WorkingDirectory $dossier `
        -ArgumentList 'node_modules\vite\bin\vite.js', '--port', "$port", '--strictPort' `
        -RedirectStandardOutput (Join-Path $racine "$($c.journaux)\front.out") `
        -RedirectStandardError (Join-Path $racine "$($c.journaux)\front.err")
    Set-Content $fiche $vite.Id, $port
    if (-not (Wait-Port $port)) { throw "Vite ne démarre pas : voir $($c.journaux)\front.err" }
    return "http://127.0.0.1:$port/"
}

# Compile si une source a changé, puis démarre Spring Boot ou le Tomcat des Réglages.
function Start-Java($port) {
    $paquet = Join-Path $racine $c.paquet
    $sources = @(Get-ChildItem -LiteralPath (Join-Path $racine 'src') -Recurse -File) + (Get-Item -LiteralPath (Join-Path $racine 'pom.xml'))
    $recent = ($sources | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime
    if (-not (Test-Path -LiteralPath $paquet) -or (Get-Item -LiteralPath $paquet).LastWriteTime -lt $recent) {
        Write-Host 'Compilation...'
        $env:JAVA_HOME = $c.jdk
        & $c.maven -B -q -f (Join-Path $racine 'pom.xml') package
        if ($LASTEXITCODE -ne 0) { throw 'La compilation a échoué.' }
    }
    $journal = Join-Path $racine $c.journaux
    New-Item -ItemType Directory -Force $journal | Out-Null
    if ($c.serveur -eq 'springboot' -and $paquet -like '*.war') {
        # JSP : « java -jar app.war » échoue si le chemin contient des espaces ; on part du dossier décompressé.
        $web = Join-Path $racine 'target\app\WEB-INF'
        $arguments = "-Ddevflow.port=$port", '-cp', "`"$web\classes;$web\lib\*`"", 'app.Application', "--server.port=$port"
    } elseif ($c.serveur -eq 'springboot') {
        $arguments = "-Ddevflow.port=$port", '-jar', "`"$paquet`"", "--server.port=$port"
    } else {
        # Un dossier Tomcat propre au projet : l'installation de Tomcat n'est pas modifiée.
        $base = Join-Path $racine 'devflow\tomcat'
        foreach ($d in 'conf', 'webapps', 'logs', 'temp', 'work') { New-Item -ItemType Directory -Force (Join-Path $base $d) | Out-Null }
        Copy-Item -LiteralPath (Join-Path $c.tomcat 'conf\web.xml') (Join-Path $base 'conf\web.xml') -Force
        (Get-Content -LiteralPath (Join-Path $racine 'devflow\server.xml.modele') -Raw -Encoding UTF8).Replace('__PORT__', "$port") |
            Set-Content -LiteralPath (Join-Path $base 'conf\server.xml') -Encoding UTF8
        $deploye = Join-Path $base 'webapps\ROOT'
        if (Test-Path -LiteralPath $deploye) { Remove-Item -LiteralPath $deploye -Recurse -Force }
        Copy-Item -LiteralPath $paquet (Join-Path $base 'webapps\ROOT.war') -Force
        $bin = Join-Path $c.tomcat 'bin'
        $arguments = "-Ddevflow.port=$port", "`"-Dcatalina.home=$($c.tomcat)`"", "`"-Dcatalina.base=$base`"",
            "`"-Djava.io.tmpdir=$(Join-Path $base 'temp')`"", '-cp', "`"$bin\bootstrap.jar;$bin\tomcat-juli.jar`"",
            'org.apache.catalina.startup.Bootstrap', 'start'
    }
    $script:serveur = Start-Process -FilePath (Join-Path $c.jdk 'bin\java.exe') -PassThru -WindowStyle Hidden `
        -WorkingDirectory $racine -ArgumentList $arguments `
        -RedirectStandardOutput (Join-Path $journal 'serveur.out') `
        -RedirectStandardError (Join-Path $journal 'serveur.err')
}

try {
    $java = $c.serveur -ne 'php'
    $outil = if ($java) { Join-Path $c.jdk 'bin\java.exe' } else { $c.php }
    if (-not (Test-Path -LiteralPath $outil)) { throw "Introuvable : $outil (voir devflow.json)" }

    # 1. La base de données
    if ($c.moteur -eq 'pgsql' -and -not (Test-Port $c.portBase)) {
        throw "PostgreSQL ne répond pas sur le port $($c.portBase). Démarrez son service puis relancez."
    }
    if ($c.moteur -eq 'mariadb' -and -not (Test-Port $c.portBase)) {
        $bin = Split-Path -Parent $c.mysql
        $mysqld = Join-Path $bin 'mysqld.exe'
        $ini = Join-Path $bin 'my.ini'
        if (-not ((Test-Path -LiteralPath $mysqld) -and (Test-Path -LiteralPath $ini))) {
            throw "MariaDB ne répond pas sur le port $($c.portBase). Démarrez-le puis relancez."
        }
        Write-Host 'Démarrage de MariaDB...'
        Start-Process -FilePath $mysqld -ArgumentList "--defaults-file=`"$ini`"", '--standalone' -WindowStyle Hidden
        if (-not (Wait-Port $c.portBase)) { throw 'MariaDB ne démarre pas. Essayez depuis le panneau XAMPP.' }
        Set-Content (Join-Path $etat 'mariadb.demarre') 'oui'
    }

    # 2. Serveur web : s'il tourne déjà, on ouvre seulement le navigateur.
    $fichier = Join-Path $etat 'serveur.txt'
    if (Test-Path $fichier) {
        $ancienPid, $ancienPort = Get-Content $fichier
        $p = Get-CimInstance Win32_Process -Filter "ProcessId=$([int]$ancienPid)"
        $marque = if ($java) { "*-Ddevflow.port=$ancienPort *" } else { "*127.0.0.1:$ancienPort*$(Split-Path -Leaf $c.routeur)*" }
        if ($p -and $p.CommandLine -like $marque) {
            Open-Projet "http://127.0.0.1:$ancienPort/"
            exit 0
        }
        Remove-Item $fichier
    }

    $port = [int]$c.portWeb
    while (Test-Port $port) { $port++ }
    if ($port -ne [int]$c.portWeb) { Write-Host "Port $($c.portWeb) occupé : utilisation du port $port." }
    $url = "http://127.0.0.1:$port/"
    # Remplace l'adresse par défaut de app/Config/App.php (ne pas la fixer dans .env, qui passerait avant).
    [Environment]::SetEnvironmentVariable('app.baseURL', $url)

    if ($java) {
        Start-Java $port
        Set-Content $fichier $script:serveur.Id, $port
        if (-not (Wait-Port $port)) { throw "Le serveur ne démarre pas : voir le dossier $($c.journaux)" }
        Open-Projet $url
        exit 0
    }

    $journal = Join-Path $racine $c.journaux
    New-Item -ItemType Directory -Force $journal | Out-Null
    $routeur = Join-Path $racine $c.routeur
    $serveur = Start-Process -FilePath $c.php -PassThru -WindowStyle Hidden `
        -WorkingDirectory (Join-Path $racine 'public') `
        -ArgumentList '-S', "127.0.0.1:$port", '-t', '.', "`"$routeur`"" `
        -RedirectStandardOutput (Join-Path $journal 'serveur.out') `
        -RedirectStandardError (Join-Path $journal 'serveur.err')
    Set-Content $fichier $serveur.Id, $port
    if (-not (Wait-Port $port)) { throw "Le serveur PHP ne démarre pas : voir $($c.journaux)\serveur.err" }
    Open-Projet $url
} catch {
    Write-Host "Erreur : $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}
