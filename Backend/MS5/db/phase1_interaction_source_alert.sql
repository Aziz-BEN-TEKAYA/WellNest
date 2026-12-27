-- A executer uniquement sur une base ms5_db creee AVANT la phase 1. Ne modifie aucune donnee.
-- La table processed_event est creee automatiquement par Hibernate (ddl-auto=update).
BEGIN;
ALTER TABLE public.interaction DROP CONSTRAINT IF EXISTS interaction_source_check;
ALTER TABLE public.interaction ADD CONSTRAINT interaction_source_check
    CHECK (source IN ('MANUAL', 'DERIVED', 'SYNTHETIC', 'ALERT'));
COMMIT;
