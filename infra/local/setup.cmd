@echo off
rem =====================================================================================
rem  WellNest - installation locale (SANS Docker) de Keycloak et Kafka. A lancer une fois.
rem  Telecharge les archives officielles dans %WELLNEST_INFRA% (par defaut : %USERPROFILE%\wellnest-infra).
rem  Prerequis : Java 21 dans le PATH (java -version). curl et tar sont fournis par Windows 10/11.
rem =====================================================================================
setlocal
if "%WELLNEST_INFRA%"=="" set "WELLNEST_INFRA=%USERPROFILE%\wellnest-infra"
set "KC_VERSION=26.8.2"
set "KAFKA_VERSION=4.1.1"
set "KAFKA_DIST=kafka_2.13-%KAFKA_VERSION%"

if not exist "%WELLNEST_INFRA%" mkdir "%WELLNEST_INFRA%"
cd /d "%WELLNEST_INFRA%" || goto :error

if exist "keycloak\bin\kc.bat" (
    echo Keycloak deja installe dans %WELLNEST_INFRA%\keycloak
) else (
    echo Telechargement de Keycloak %KC_VERSION% ...
    curl -fL -o keycloak.zip "https://github.com/keycloak/keycloak/releases/download/%KC_VERSION%/keycloak-%KC_VERSION%.zip" || goto :error
    tar -xf keycloak.zip || goto :error
    ren "keycloak-%KC_VERSION%" keycloak || goto :error
    del keycloak.zip
)

if exist "kafka\bin\windows\kafka-server-start.bat" (
    echo Kafka deja installe dans %WELLNEST_INFRA%\kafka
) else (
    echo Telechargement de Kafka %KAFKA_VERSION% ...
    curl -fL -o kafka.tgz "https://downloads.apache.org/kafka/%KAFKA_VERSION%/%KAFKA_DIST%.tgz" || curl -fL -o kafka.tgz "https://archive.apache.org/dist/kafka/%KAFKA_VERSION%/%KAFKA_DIST%.tgz" || goto :error
    tar -xzf kafka.tgz || goto :error
    rem Nom court : les scripts Windows de Kafka n'aiment pas les chemins longs
    ren "%KAFKA_DIST%" kafka || goto :error
    del kafka.tgz
)

echo.
echo Installation terminee dans %WELLNEST_INFRA%
echo Demarrer : infra\local\start-keycloak.cmd puis infra\local\start-kafka.cmd (chacun dans son terminal)
exit /b 0

:error
echo ECHEC de l'installation (voir le message ci-dessus).
exit /b 1
