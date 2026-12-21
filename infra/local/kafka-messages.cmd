@echo off
rem =====================================================================================
rem  WellNest - affiche les messages d'un topic Kafka (depuis le debut), sans Docker.
rem  Exemples :
rem    infra\local\kafka-messages.cmd                                   (liste des topics)
rem    infra\local\kafka-messages.cmd wellnest.activity.session-completed
rem  Arret : Ctrl+C.
rem  (Java appele directement : voir la remarque dans start-kafka.cmd)
rem =====================================================================================
setlocal
if "%WELLNEST_INFRA%"=="" set "WELLNEST_INFRA=%USERPROFILE%\wellnest-infra"
set "KAFKA_HOME=%WELLNEST_INFRA%\kafka"
set "KAFKA_HOME_FWD=%KAFKA_HOME:\=/%"
set "JAVA=java"
if not "%JAVA_HOME%"=="" set "JAVA=%JAVA_HOME%\bin\java"
set "RUN="%JAVA%" -Dlog4j2.configurationFile=file:///%KAFKA_HOME_FWD%/config/tools-log4j2.yaml -cp "%KAFKA_HOME%\libs\*""

if "%~1"=="" (
    %RUN% org.apache.kafka.tools.TopicCommand --bootstrap-server localhost:9092 --list
    exit /b
)
%RUN% org.apache.kafka.tools.consumer.ConsoleConsumer --bootstrap-server localhost:9092 --topic %1 --from-beginning --property print.key=true
