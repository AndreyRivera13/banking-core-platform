-- V1 — Crear tabla de transacciones bancarias
CREATE TABLE IF NOT EXISTS transactions (
    id                 VARCHAR(36)    PRIMARY KEY,
    source_account_id  VARCHAR(36)    NOT NULL,
    target_account_id  VARCHAR(36)    NOT NULL,
    amount             DECIMAL(20,2)  NOT NULL,
    description        VARCHAR(255),
    status             VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
    failure_reason     VARCHAR(500),
    created_at         TIMESTAMP      NOT NULL DEFAULT NOW(),
    completed_at       TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_trx_source_account ON transactions(source_account_id);
CREATE INDEX IF NOT EXISTS idx_trx_status         ON transactions(status);
CREATE INDEX IF NOT EXISTS idx_trx_created_at     ON transactions(created_at DESC);
