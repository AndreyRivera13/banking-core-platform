-- ms-account-service schema
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE accounts (
    id              VARCHAR(36)     PRIMARY KEY DEFAULT gen_random_uuid()::text,
    owner_id        VARCHAR(36)     NOT NULL,
    account_number  VARCHAR(20)     NOT NULL UNIQUE,
    account_type    VARCHAR(20)     NOT NULL DEFAULT 'SAVINGS',
    balance         NUMERIC(18, 2)  NOT NULL DEFAULT 0,
    currency        VARCHAR(3)      NOT NULL DEFAULT 'COP',
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',
    failed_attempts INT             NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

-- Índice B-Tree para búsqueda por propietario
CREATE INDEX idx_accounts_owner_id ON accounts(owner_id);

-- Índice parcial: solo cuentas activas (las más consultadas)
CREATE INDEX idx_accounts_active ON accounts(owner_id)
    WHERE status = 'ACTIVE';

-- Índice único para número de cuenta
CREATE UNIQUE INDEX idx_accounts_number ON accounts(account_number);

-- Vista de cuentas activas con saldo
CREATE VIEW v_active_accounts AS
    SELECT id, owner_id, account_number, account_type, balance, currency
    FROM accounts
    WHERE status = 'ACTIVE';

-- Auditoría
CREATE TABLE account_audit_log (
    id          BIGSERIAL   PRIMARY KEY,
    account_id  VARCHAR(36) NOT NULL,
    operation   VARCHAR(10) NOT NULL,
    old_data    JSONB,
    new_data    JSONB,
    changed_at  TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_account_audit ON account_audit_log(account_id, changed_at DESC);

-- Función de auditoría
CREATE OR REPLACE FUNCTION fn_audit_account()
    RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO account_audit_log(account_id, operation, old_data, new_data)
    VALUES (
        COALESCE(NEW.id, OLD.id),
        TG_OP,
        CASE WHEN TG_OP != 'INSERT' THEN row_to_json(OLD)::jsonb END,
        CASE WHEN TG_OP != 'DELETE' THEN row_to_json(NEW)::jsonb END
    );
    RETURN NULL;
END; $$;

CREATE TRIGGER trg_audit_account
    AFTER INSERT OR UPDATE OR DELETE ON accounts
    FOR EACH ROW EXECUTE FUNCTION fn_audit_account();
