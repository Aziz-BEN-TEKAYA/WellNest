-- MS4 Sleep & Mental Wellness (PostgreSQL, base ms4_db) : user_id BIGINT -> VARCHAR(100)
-- A executer UNE fois sur une base creee avant l'harmonisation des identifiants (userId en texte,
-- comme le "sub" de Keycloak). hibernate ddl-auto=update ne change jamais le type d'une colonne existante.
-- Les donnees sont conservees : 1 devient '1'. Une base neuve n'a pas besoin de ce script.
--
-- psql -h localhost -U postgres -d ms4_db -f ms4_user_id_varchar_postgresql.sql

ALTER TABLE mood_entries        ALTER COLUMN user_id TYPE VARCHAR(100) USING user_id::VARCHAR;
ALTER TABLE sleep_records       ALTER COLUMN user_id TYPE VARCHAR(100) USING user_id::VARCHAR;
ALTER TABLE stress_entries      ALTER COLUMN user_id TYPE VARCHAR(100) USING user_id::VARCHAR;
ALTER TABLE wellness_activities ALTER COLUMN user_id TYPE VARCHAR(100) USING user_id::VARCHAR;
ALTER TABLE wellness_reminders  ALTER COLUMN user_id TYPE VARCHAR(100) USING user_id::VARCHAR;
