@echo off
rem Genere par FluxFlow. N'arrete que ce que lancer.bat a demarre.
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "devflow\arreter.ps1"
if errorlevel 1 pause
