@echo off
rem Genere par FluxFlow. Vos commandes personnelles vont dans lancer.local.bat.
cd /d "%~dp0"
if exist lancer.local.bat call ".\lancer.local.bat"
powershell -NoProfile -ExecutionPolicy Bypass -File "devflow\lancer.ps1"
if errorlevel 1 pause
