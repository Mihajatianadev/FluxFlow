@echo off
rem Construit build\FluxFlow\FluxFlow.exe
setlocal
cd /d "%~dp0"

if not defined DEVFLOW_JDK set "DEVFLOW_JDK=C:\Program Files\Java\jdk-21.0.12.1"
if not exist "%DEVFLOW_JDK%\bin\jpackage.exe" (
    echo JDK 17 ou plus introuvable : "%DEVFLOW_JDK%"
    echo Definissez la variable DEVFLOW_JDK avec le chemin de votre JDK.
    exit /b 1
)
set "JAVA_HOME=%DEVFLOW_JDK%"

rem L'interface (Svelte) est compilee dans src\main\resources\web.
pushd interface
if not exist node_modules call npm install
if errorlevel 1 exit /b 1
call npm run build
if errorlevel 1 exit /b 1
popd

call mvn -q clean package
if errorlevel 1 exit /b 1

if exist "build\FluxFlow" rmdir /s /q "build\FluxFlow"
if exist "build\FluxFlow" (
    echo Impossible de remplacer build\FluxFlow. Fermez FluxFlow puis recommencez.
    exit /b 1
)

"%DEVFLOW_JDK%\bin\jpackage.exe" --type app-image --name FluxFlow --app-version 0.2.0 ^
    --icon fluxflow.ico --input target\dist --main-jar devflow.jar --main-class devflow.Main ^
    --add-modules java.desktop,java.logging,java.compiler,jdk.httpserver --dest build
if errorlevel 1 exit /b 1

echo.
echo OK : "%~dp0build\FluxFlow\FluxFlow.exe"
