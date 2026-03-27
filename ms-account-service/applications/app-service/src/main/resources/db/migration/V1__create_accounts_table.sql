-- ============================================================
-- V1 — Crear tabla de cuentas bancarias
-- ms-account-service
-- ============================================================

CREATE TABLE IF NOT EXISTS accounts (
    id              VARCHAR(36)      PRIMARY KEY,
    owner_id        VARCHAR(36)      NOT NULL,
    account_number  VARCHAR(16)      NOT NULL UNIQUE,
    balance         DECIMAL(20, 2)   NOT NULL DEFAULT 0.00,
    account_type    VARCHAR(20)      NOT NULL CHECK (account_type IN ('SAVINGS','CHECKING','INVESTMENT')),
    status          VARCHAR(20)      NOT NULL CHECK (status IN ('ACTIVE','BLOCKED','CLOSED')) DEFAULT 'ACTIVE',
    created_at      TIMESTAMP        NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP        NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_accounts_owner_id ON accounts(owner_id);
CREATE INDEX IF NOT EXISTS idx_accounts_status   ON accounts(status);
