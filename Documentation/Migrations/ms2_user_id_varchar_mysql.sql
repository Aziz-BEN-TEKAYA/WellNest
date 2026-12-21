-- MS2 Physical Activity (MySQL, base ms2_db) : user_id BIGINT -> VARCHAR(100)
-- A executer UNE fois sur une base creee avant l'harmonisation des identifiants (userId en texte,
-- comme le "sub" de Keycloak). hibernate ddl-auto=update ne change jamais le type d'une colonne existante.
-- Les donnees sont conservees : 1 devient '1'. Une base neuve n'a pas besoin de ce script.
--
-- XAMPP :  c:\xampp\mysql\bin\mysql.exe -uroot ms2_db < ms2_user_id_varchar_mysql.sql

ALTER TABLE activity_goal          MODIFY user_id VARCHAR(100) NOT NULL;
ALTER TABLE activity_restriction   MODIFY user_id VARCHAR(100) NOT NULL;
ALTER TABLE activity_session       MODIFY user_id VARCHAR(100) NOT NULL;
ALTER TABLE daily_activity_summary MODIFY user_id VARCHAR(100) NOT NULL;
ALTER TABLE mobility_alert         MODIFY user_id VARCHAR(100) NOT NULL;
ALTER TABLE sedentary_period       MODIFY user_id VARCHAR(100) NOT NULL;
