-- Lectures du compte au standard ADR 0004 (docs/backend/standard-service.md) :
-- - compteurs de signalements tenus par UserReportProjection, que le catalogue de la console filtre et trie ;
-- - historique des suspensions et des droits Premium, une ligne par entrée (les colonnes de la dernière suspension et
--   du droit en cours quittent user_entry, qui garde status et suspended_until pour la console et le balayeur) ;
-- - le statut public se lit depuis le compte (UserStatus.of) : sa table disparaît.

ALTER TABLE public.user_entry
    ADD COLUMN open_reports integer DEFAULT 0 NOT NULL,
    ADD COLUMN total_reports integer DEFAULT 0 NOT NULL,
    ADD COLUMN last_reported_at timestamp without time zone,
    DROP COLUMN suspension_id,
    DROP COLUMN suspension_reason,
    DROP COLUMN suspension_note,
    DROP COLUMN suspended_by,
    DROP COLUMN suspended_at,
    DROP COLUMN reinstated_at,
    DROP COLUMN reinstated_by,
    DROP COLUMN reinstatement_reason,
    DROP COLUMN reinstatement_note,
    DROP COLUMN premium_source,
    DROP COLUMN premium_until,
    DROP COLUMN premium_granted_by,
    DROP COLUMN premium_granted_at;

CREATE INDEX idx_user_entry_open_reports ON public.user_entry USING btree (open_reports);

COMMENT ON TABLE public.user_entry IS 'Compte servi (User), tenu par UserProjection : ressources account et user-status, catalogue de la console';
COMMENT ON COLUMN public.user_entry.suspended_until IS 'Échéance de la suspension en cours ; NULL = définitive, ou aucune';
COMMENT ON COLUMN public.user_entry.open_reports IS 'Signalements ouverts reçus';
COMMENT ON COLUMN public.user_entry.total_reports IS 'Signalements reçus depuis toujours';
COMMENT ON COLUMN public.user_entry.last_reported_at IS 'Date du dernier signalement reçu';

CREATE TABLE public.user_suspension (
    suspension_id character varying(255) NOT NULL,
    user_id character varying(255) NOT NULL,
    reason character varying(40) NOT NULL,
    note character varying(500),
    suspended_by character varying(255) NOT NULL,
    suspended_at timestamp without time zone NOT NULL,
    suspended_until timestamp without time zone,
    reinstated_at timestamp without time zone,
    reinstated_by character varying(255),
    reinstatement_reason character varying(20),
    reinstatement_note character varying(500),
    CONSTRAINT user_suspension_pkey PRIMARY KEY (suspension_id),
    CONSTRAINT fk_user_suspension_user FOREIGN KEY (user_id) REFERENCES public.user_entry(user_id) ON DELETE CASCADE
);

CREATE INDEX idx_user_suspension_user ON public.user_suspension USING btree (user_id);

COMMENT ON TABLE public.user_suspension IS 'Historique des suspensions d''un compte (console), notes internes comprises';

CREATE TABLE public.user_premium (
    premium_id character varying(255) NOT NULL,
    user_id character varying(255) NOT NULL,
    source character varying(20) NOT NULL,
    premium_until timestamp without time zone,
    granted_by character varying(255) NOT NULL,
    granted_at timestamp without time zone NOT NULL,
    revoked_at timestamp without time zone,
    revoked_by character varying(255),
    revocation_note character varying(500),
    CONSTRAINT user_premium_pkey PRIMARY KEY (premium_id),
    CONSTRAINT fk_user_premium_user FOREIGN KEY (user_id) REFERENCES public.user_entry(user_id) ON DELETE CASCADE
);

CREATE INDEX idx_user_premium_user ON public.user_premium USING btree (user_id);

COMMENT ON TABLE public.user_premium IS 'Historique des droits Premium d''un compte (console)';

DROP TABLE public.user_status;
