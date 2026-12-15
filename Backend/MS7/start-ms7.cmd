@echo off
rem Demarre l'AI Engine (MS7) sur http://localhost:8087
rem   start-ms7.cmd         demarrage normal
rem   start-ms7.cmd demo    cree d'abord 12 seniors simules (en attendant les donnees des autres microservices)
setlocal
cd /d "%~dp0"
set "PYTHONIOENCODING=utf-8"

if not exist ".venv\Scripts\python.exe" (
    echo Creation de l'environnement Python...
    py -3 -m venv .venv || exit /b 1
)
rem Rapide si tout est deja installe ; necessaire apres un git pull qui change requirements.txt
".venv\Scripts\python.exe" -m pip install -q --disable-pip-version-check -r requirements.txt || exit /b 1

if /i "%~1"=="demo" (
    ".venv\Scripts\python.exe" -m app.demo || exit /b 1
)
".venv\Scripts\python.exe" -m app.main
