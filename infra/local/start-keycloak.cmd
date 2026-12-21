@echo off
rem =====================================================================================
rem  WellNest - demarre Keycloak SANS Docker sur http://localhost:8180 (realm "wellnest").
rem  A chaque demarrage, recopie depuis le depot le realm et le theme de login WellNest.
rem  Le realm n'est importe que s'il n'existe pas encore (voir le guide pour le reinitialiser).
rem  Arret : Ctrl+C dans ce terminal.
rem =====================================================================================
setlocal
if "%WELLNEST_INFRA%"=="" set "WELLNEST_INFRA=%USERPROFILE%\wellnest-infra"
set "KC_HOME=%WELLNEST_INFRA%\keycloak"
set "REPO_INFRA=%~dp0.."

if not exist "%KC_HOME%\bin\kc.bat" (
    echo Keycloak introuvable dans %KC_HOME% : lancer d'abord infra\local\setup.cmd
    exit /b 1
)

if not exist "%KC_HOME%\data\import" mkdir "%KC_HOME%\data\import"
copy /Y "%REPO_INFRA%\keycloak\realm-wellnest.json" "%KC_HOME%\data\import\realm-wellnest.json" >nul
xcopy /E /I /Y /Q "%REPO_INFRA%\keycloak\themes\wellnest" "%KC_HOME%\themes\wellnest" >nul

rem Compte administrateur de DEVELOPPEMENT (memes valeurs que docker-compose.yml), cree au premier demarrage
set "KC_BOOTSTRAP_ADMIN_USERNAME=admin"
set "KC_BOOTSTRAP_ADMIN_PASSWORD=admin"

call "%KC_HOME%\bin\kc.bat" start-dev --http-port=8180 --import-realm --health-enabled=true ^
    --spi-theme--cache-themes=false --spi-theme--cache-templates=false --spi-theme--static-max-age=-1
