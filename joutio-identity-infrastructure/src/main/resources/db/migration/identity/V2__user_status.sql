-- Statut public d'un compte (UserStatusAggregate, ressource user-status) : suspendu ou non, Premium ou non, jamais le
-- motif ni l'origine du droit. Nourri par UserStatusPolicy ; effacé avec le compte.
CREATE TABLE public.user_status (
    user_id character varying(255) NOT NULL,
    status character varying(20) NOT NULL,
    suspended_until timestamp without time zone,
    premium boolean NOT NULL,
    premium_until timestamp without time zone,
    version bigint NOT NULL,
    CONSTRAINT user_status_pkey PRIMARY KEY (user_id),
    CONSTRAINT chk_user_status_status CHECK (((status)::text = ANY (ARRAY['ACTIVE'::text, 'SUSPENDED'::text])))
);

COMMENT ON TABLE public.user_status IS 'Statut public d''un compte (UserStatusAggregate) : ressource user-status';
COMMENT ON COLUMN public.user_status.suspended_until IS 'Échéance de la suspension en cours (NULL : définitive, ou aucune)';
COMMENT ON COLUMN public.user_status.premium IS 'Un droit Premium est accordé (l''échéance se juge à la lecture)';
COMMENT ON COLUMN public.user_status.version IS 'Séquence du dernier événement du statut appliqué';

COMMENT ON TABLE public.user_entry IS 'Compte (User) tel que le portent les événements de UserAggregate : ressource account';
COMMENT ON COLUMN public.user_entry.version IS 'Séquence du dernier événement de UserAggregate appliqué';
