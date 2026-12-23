-- Schéma de joutio-identity : migrations compressées à la remise à zéro de la prod (2026-12-23).
-- Tables Axon (V0) fournies par le SDK. Une évolution ajoute une migration V2, V3…

CREATE TABLE account_deletion_audit (
    deletion_id character varying(255) NOT NULL,
    user_id character varying(255) NOT NULL,
    requested_at timestamp without time zone NOT NULL,
    completed_at timestamp without time zone,
    status character varying(20) NOT NULL,
    CONSTRAINT chk_account_deletion_status CHECK (((status)::text = ANY (ARRAY[('REQUESTED'::character varying)::text, ('COMPLETED'::character varying)::text, ('FAILED'::character varying)::text])))
);

CREATE TABLE account_deletion_code (
    email character varying(255) NOT NULL,
    user_id character varying(255) NOT NULL,
    code_hash character varying(255) NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    expires_at timestamp without time zone NOT NULL,
    created_at timestamp without time zone NOT NULL,
    consumed_at timestamp without time zone
);

CREATE TABLE email_claim (
    email character varying(255) NOT NULL,
    user_id character varying(255) NOT NULL,
    created_at timestamp without time zone NOT NULL
);

CREATE TABLE oauth2_authorization (
    id character varying(100) NOT NULL,
    registered_client_id character varying(100) NOT NULL,
    principal_name character varying(200) NOT NULL,
    authorization_grant_type character varying(100) NOT NULL,
    authorized_scopes character varying(1000) DEFAULT NULL::character varying,
    attributes text,
    state character varying(500) DEFAULT NULL::character varying,
    authorization_code_value text,
    authorization_code_issued_at timestamp with time zone,
    authorization_code_expires_at timestamp with time zone,
    authorization_code_metadata text,
    access_token_value text,
    access_token_issued_at timestamp with time zone,
    access_token_expires_at timestamp with time zone,
    access_token_metadata text,
    access_token_type character varying(100) DEFAULT NULL::character varying,
    access_token_scopes character varying(1000) DEFAULT NULL::character varying,
    oidc_id_token_value text,
    oidc_id_token_issued_at timestamp with time zone,
    oidc_id_token_expires_at timestamp with time zone,
    oidc_id_token_metadata text,
    refresh_token_value text,
    refresh_token_issued_at timestamp with time zone,
    refresh_token_expires_at timestamp with time zone,
    refresh_token_metadata text,
    user_code_value text,
    user_code_issued_at timestamp with time zone,
    user_code_expires_at timestamp with time zone,
    user_code_metadata text,
    device_code_value text,
    device_code_issued_at timestamp with time zone,
    device_code_expires_at timestamp with time zone,
    device_code_metadata text
);

CREATE TABLE oauth2_authorization_consent (
    registered_client_id character varying(100) NOT NULL,
    principal_name character varying(200) NOT NULL,
    authorities character varying(1000) NOT NULL
);

CREATE TABLE oauth2_registered_client (
    id character varying(100) NOT NULL,
    client_id character varying(100) NOT NULL,
    client_id_issued_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    client_secret character varying(200) DEFAULT NULL::character varying,
    client_secret_expires_at timestamp with time zone,
    client_name character varying(200) NOT NULL,
    client_authentication_methods character varying(1000) NOT NULL,
    authorization_grant_types character varying(1000) NOT NULL,
    redirect_uris character varying(1000) DEFAULT NULL::character varying,
    post_logout_redirect_uris character varying(1000) DEFAULT NULL::character varying,
    scopes character varying(1000) NOT NULL,
    client_settings character varying(2000) NOT NULL,
    token_settings character varying(2000) NOT NULL
);

CREATE TABLE sign_in (
    sign_in_id character varying(255) NOT NULL,
    user_id character varying(255) NOT NULL,
    channel character varying(16) NOT NULL,
    pending_actions character varying(64) NOT NULL,
    expires_at timestamp without time zone NOT NULL
);

CREATE TABLE spring_session (
    primary_id character(36) NOT NULL,
    session_id character(36) NOT NULL,
    creation_time bigint NOT NULL,
    last_access_time bigint NOT NULL,
    max_inactive_interval integer NOT NULL,
    expiry_time bigint NOT NULL,
    principal_name character varying(100)
);

CREATE TABLE spring_session_attributes (
    session_primary_id character(36) NOT NULL,
    attribute_name character varying(200) NOT NULL,
    attribute_bytes bytea NOT NULL
);

CREATE TABLE user_entry (
    user_id character varying(255) NOT NULL,
    email character varying(255) NOT NULL,
    created_at timestamp without time zone NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    suspended_until timestamp without time zone,
    birth_date date,
    terms_version character varying(32),
    terms_accepted_at timestamp without time zone,
    version bigint DEFAULT 0 NOT NULL,
    open_reports integer DEFAULT 0 NOT NULL,
    total_reports integer DEFAULT 0 NOT NULL,
    last_reported_at timestamp without time zone,
    staff boolean DEFAULT false NOT NULL,
    CONSTRAINT chk_user_entry_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('SUSPENDED'::character varying)::text, ('DELETED'::character varying)::text])))
);

CREATE TABLE user_login_code (
    email character varying(255) NOT NULL,
    code_hash character varying(255) NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    expires_at timestamp without time zone NOT NULL,
    created_at timestamp without time zone NOT NULL,
    consumed_at timestamp without time zone
);

CREATE TABLE user_premium (
    premium_id character varying(255) NOT NULL,
    user_id character varying(255) NOT NULL,
    source character varying(20) NOT NULL,
    premium_until timestamp without time zone,
    granted_by character varying(255) NOT NULL,
    granted_at timestamp without time zone NOT NULL,
    revoked_at timestamp without time zone,
    revoked_by character varying(255),
    revocation_note character varying(500)
);

CREATE TABLE user_report (
    report_id character varying(255) NOT NULL,
    thread_id character varying(255) NOT NULL,
    target_user_id character varying(255) NOT NULL,
    reporter_id character varying(255) NOT NULL,
    comment character varying(500),
    context character varying(20) NOT NULL,
    game_id character varying(255),
    target_pseudonym character varying(100),
    status character varying(20) NOT NULL,
    created_at timestamp without time zone NOT NULL,
    reviewed_by character varying(255),
    reviewed_at timestamp without time zone,
    resolution_note character varying(500),
    CONSTRAINT chk_user_report_context CHECK (((context)::text = ANY (ARRAY[('PROFILE'::character varying)::text, ('GAME'::character varying)::text]))),
    CONSTRAINT chk_user_report_status CHECK (((status)::text = ANY (ARRAY[('OPEN'::character varying)::text, ('RESOLVED'::character varying)::text, ('DISMISSED'::character varying)::text])))
);

CREATE TABLE user_report_reason (
    report_id character varying(255) NOT NULL,
    reason character varying(32) NOT NULL,
    CONSTRAINT chk_user_report_reason CHECK (((reason)::text = ANY (ARRAY[('HARASSMENT'::character varying)::text, ('HATE_SPEECH'::character varying)::text, ('INAPPROPRIATE_CONTENT'::character varying)::text, ('CHEATING'::character varying)::text, ('SPAM'::character varying)::text, ('OTHER'::character varying)::text])))
);

CREATE TABLE user_social_providers_entry (
    user_id character varying(255) NOT NULL,
    provider character varying(50) NOT NULL
);

CREATE TABLE user_suspension (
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
    reinstatement_note character varying(500)
);

ALTER TABLE account_deletion_audit
    ADD CONSTRAINT account_deletion_audit_pkey PRIMARY KEY (deletion_id);

ALTER TABLE account_deletion_code
    ADD CONSTRAINT account_deletion_code_pkey PRIMARY KEY (email);

ALTER TABLE email_claim
    ADD CONSTRAINT email_claim_pkey PRIMARY KEY (email);

ALTER TABLE oauth2_authorization_consent
    ADD CONSTRAINT oauth2_authorization_consent_pkey PRIMARY KEY (registered_client_id, principal_name);

ALTER TABLE oauth2_authorization
    ADD CONSTRAINT oauth2_authorization_pkey PRIMARY KEY (id);

ALTER TABLE oauth2_registered_client
    ADD CONSTRAINT oauth2_registered_client_pkey PRIMARY KEY (id);

ALTER TABLE user_social_providers_entry
    ADD CONSTRAINT pk_user_social_providers_entry PRIMARY KEY (user_id, provider);

ALTER TABLE sign_in
    ADD CONSTRAINT sign_in_pkey PRIMARY KEY (sign_in_id);

ALTER TABLE spring_session_attributes
    ADD CONSTRAINT spring_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name);

ALTER TABLE spring_session
    ADD CONSTRAINT spring_session_pk PRIMARY KEY (primary_id);

ALTER TABLE user_entry
    ADD CONSTRAINT user_entry_pkey PRIMARY KEY (user_id);

ALTER TABLE user_login_code
    ADD CONSTRAINT user_login_code_pkey PRIMARY KEY (email);

ALTER TABLE user_premium
    ADD CONSTRAINT user_premium_pkey PRIMARY KEY (premium_id);

ALTER TABLE user_report
    ADD CONSTRAINT user_report_pkey PRIMARY KEY (report_id);

ALTER TABLE user_report_reason
    ADD CONSTRAINT user_report_reason_pkey PRIMARY KEY (report_id, reason);

ALTER TABLE user_suspension
    ADD CONSTRAINT user_suspension_pkey PRIMARY KEY (suspension_id);

CREATE INDEX idx_account_deletion_user ON account_deletion_audit USING btree (user_id);

CREATE INDEX idx_sign_in_expires_at ON sign_in USING btree (expires_at);

CREATE INDEX idx_sign_in_user ON sign_in USING btree (user_id);

CREATE INDEX idx_user_entry_email ON user_entry USING btree (email);

CREATE INDEX idx_user_entry_open_reports ON user_entry USING btree (open_reports);

CREATE INDEX idx_user_entry_status_until ON user_entry USING btree (status, suspended_until);

CREATE INDEX idx_user_premium_user ON user_premium USING btree (user_id);

CREATE INDEX idx_user_report_status_created ON user_report USING btree (status, created_at);

CREATE INDEX idx_user_report_target_status ON user_report USING btree (target_user_id, status);

CREATE INDEX idx_user_report_thread ON user_report USING btree (thread_id);

CREATE INDEX idx_user_social_providers_entry_user_id ON user_social_providers_entry USING btree (user_id);

CREATE INDEX idx_user_suspension_user ON user_suspension USING btree (user_id);

CREATE UNIQUE INDEX spring_session_ix1 ON spring_session USING btree (session_id);

CREATE INDEX spring_session_ix2 ON spring_session USING btree (expiry_time);

CREATE INDEX spring_session_ix3 ON spring_session USING btree (principal_name);

CREATE UNIQUE INDEX uq_user_entry_active_email ON user_entry USING btree (email) WHERE ((status)::text <> 'DELETED'::text);

CREATE UNIQUE INDEX uq_user_report_open_thread ON user_report USING btree (thread_id) WHERE ((status)::text = 'OPEN'::text);

ALTER TABLE user_premium
    ADD CONSTRAINT fk_user_premium_user FOREIGN KEY (user_id) REFERENCES user_entry(user_id) ON DELETE CASCADE;

ALTER TABLE user_report_reason
    ADD CONSTRAINT fk_user_report_reason_report FOREIGN KEY (report_id) REFERENCES user_report(report_id) ON DELETE CASCADE;

ALTER TABLE user_report
    ADD CONSTRAINT fk_user_report_reporter FOREIGN KEY (reporter_id) REFERENCES user_entry(user_id) ON DELETE CASCADE;

ALTER TABLE user_report
    ADD CONSTRAINT fk_user_report_target FOREIGN KEY (target_user_id) REFERENCES user_entry(user_id) ON DELETE CASCADE;

ALTER TABLE user_social_providers_entry
    ADD CONSTRAINT fk_user_social_providers_entry_user FOREIGN KEY (user_id) REFERENCES user_entry(user_id) ON DELETE CASCADE;

ALTER TABLE user_suspension
    ADD CONSTRAINT fk_user_suspension_user FOREIGN KEY (user_id) REFERENCES user_entry(user_id) ON DELETE CASCADE;

ALTER TABLE spring_session_attributes
    ADD CONSTRAINT spring_session_attributes_fk FOREIGN KEY (session_primary_id) REFERENCES spring_session(primary_id) ON DELETE CASCADE;
