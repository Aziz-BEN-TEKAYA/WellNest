@echo off
rem =====================================================================================
rem  WellNest - demarre Kafka SANS Docker sur localhost:9092 (mode KRaft, sans ZooKeeper).
rem  Premier demarrage : formate le stockage dans %WELLNEST_INFRA%\data\kafka.
rem  Les topics wellnest.* sont crees par les microservices au demarrage.
rem  Arret : Ctrl+C dans ce terminal.
rem
rem  Java est appele directement (classpath "libs\*") : les scripts Windows fournis par Kafka
rem  listent ses ~110 jars un par un et depassent la limite de 8191 caracteres de cmd.
rem =====================================================================================
setlocal
if "%WELLNEST_INFRA%"=="" set "WELLNEST_INFRA=%USERPROFILE%\wellnest-infra"
set "KAFKA_HOME=%WELLNEST_INFRA%\kafka"
set "DATA_DIR=%WELLNEST_INFRA%\data\kafka"
set "CONFIG=%WELLNEST_INFRA%\data\kafka-server.properties"

if not exist "%KAFKA_HOME%\libs" (
    echo Kafka introuvable dans %KAFKA_HOME% : lancer d'abord infra\local\setup.cmd
    exit /b 1
)
if not exist "%DATA_DIR%" mkdir "%DATA_DIR%"

set "JAVA=java"
if not "%JAVA_HOME%"=="" set "JAVA=%JAVA_HOME%\bin\java"
set "CP=%KAFKA_HOME%\libs\*"
set "KAFKA_HOME_FWD=%KAFKA_HOME:\=/%"
set "DATA_DIR_FWD=%DATA_DIR:\=/%"

rem Configuration = celle fournie par Kafka + dossier de donnees local (chemin en "/" pour le format .properties)
copy /Y "%KAFKA_HOME%\config\server.properties" "%CONFIG%" >nul
>>"%CONFIG%" echo.
>>"%CONFIG%" echo log.dirs=%DATA_DIR_FWD%
>>"%CONFIG%" echo num.partitions=3

if exist "%DATA_DIR%\meta.properties" goto :start
echo Premier demarrage : formatage du stockage Kafka...
set "TOOLS_LOG=-Dlog4j2.configurationFile=file:///%KAFKA_HOME_FWD%/config/tools-log4j2.yaml"
for /f "usebackq delims=" %%i in (`""%JAVA%" %TOOLS_LOG% -cp "%CP%" kafka.tools.StorageTool random-uuid"`) do set "CLUSTER_ID=%%i"
"%JAVA%" %TOOLS_LOG% -cp "%CP%" kafka.tools.StorageTool format --standalone -t %CLUSTER_ID% -c "%CONFIG%" || exit /b 1

:start
echo Kafka demarre sur localhost:9092 (Ctrl+C pour arreter)
"%JAVA%" -Xmx1G -Xms1G -server -XX:+UseG1GC -Djava.awt.headless=true ^
    "-Dkafka.logs.dir=%WELLNEST_INFRA%\data\kafka-app-logs" ^
    "-Dlog4j2.configurationFile=file:///%KAFKA_HOME_FWD%/config/log4j2.yaml" ^
    -cp "%CP%" kafka.Kafka "%CONFIG%"
