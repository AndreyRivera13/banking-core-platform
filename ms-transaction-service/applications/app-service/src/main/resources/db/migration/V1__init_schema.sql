-- =============================================================================
-- ms-transaction-service — Migración V1
-- Demuestra: DDL, DML, índices, vistas, triggers, PL/pgSQL, SAVEPOINT
-- =============================================================================

-- ─── EXTENSIONES ─────────────────────────────────────────────────────────────
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ─── TABLA PRINCIPAL: transactions ───────────────────────────────────────────
CREATE TABLE transactions (
    id                  VARCHAR(36)     PRIMARY KEY DEFAULT gen_random_uuid()::text,
    source_account_id   VARCHAR(36)     NOT NULL,
    target_account_id   VARCHAR(36)     NOT NULL,
    amount              NUMERIC(18, 2)  NOT NULL CHECK (amount > 0),
    description         VARCHAR(255),
    status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING'
                            CHECK (status IN ('PENDING','COMPLETED','FAILED','REVERSED')),
    transaction_type    VARCHAR(30)     NOT NULL DEFAULT 'TRANSFER',
    reference_code      VARCHAR(50)     UNIQUE,
    error_message       VARCHAR(500),
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    completed_at        TIMESTAMPTZ
);

-- ─── ÍNDICES (B-Tree, parcial, compuesto) ────────────────────────────────────

-- B-Tree estándar para consultas por cuenta
CREATE INDEX idx_tx_source_account
    ON transactions(source_account_id);

CREATE INDEX idx_tx_target_account
    ON transactions(target_account_id);

-- Índice parcial: solo transacciones PENDING (menos espacio, más rápido)
-- Útil porque la mayoría de consultas operativas son sobre transacciones pendientes
CREATE INDEX idx_tx_pending
    ON transactions(created_at DESC)
    WHERE status = 'PENDING';

-- Índice compuesto para reporting por período
CREATE INDEX idx_tx_account_date
    ON transactions(source_account_id, created_at DESC);

-- Índice para búsqueda por código de referencia
CREATE UNIQUE INDEX idx_tx_reference
    ON transactions(reference_code)
    WHERE reference_code IS NOT NULL;

-- ─── TABLA DE AUDITORÍA ───────────────────────────────────────────────────────
CREATE TABLE transaction_audit_log (
    id              BIGSERIAL       PRIMARY KEY,
    transaction_id  VARCHAR(36)     NOT NULL,
    operation       VARCHAR(10)     NOT NULL,   -- INSERT, UPDATE, DELETE
    old_data        JSONB,                       -- Estado anterior (JSON binario)
    new_data        JSONB,                       -- Estado nuevo
    changed_by      VARCHAR(100),
    changed_at      TIMESTAMPTZ     DEFAULT NOW(),
    ip_address      INET
);

-- Índice GIN sobre JSONB para queries sobre el JSON de auditoría
CREATE INDEX idx_audit_new_data ON transaction_audit_log USING gin(new_data);
CREATE INDEX idx_audit_transaction_id ON transaction_audit_log(transaction_id);

-- ─── VISTA: Resumen de transacciones activas ─────────────────────────────────
CREATE VIEW v_active_transactions AS
    SELECT
        id,
        source_account_id,
        target_account_id,
        amount,
        status,
        created_at,
        EXTRACT(EPOCH FROM (NOW() - created_at)) / 60 AS minutes_elapsed
    FROM transactions
    WHERE status IN ('PENDING', 'COMPLETED')
      AND created_at > NOW() - INTERVAL '24 hours';

-- Vista materializada para reporting (se refresca periódicamente)
CREATE MATERIALIZED VIEW mv_daily_transaction_summary AS
    SELECT
        DATE(created_at)            AS tx_date,
        COUNT(*)                    AS total_transactions,
        SUM(amount)                 AS total_amount,
        AVG(amount)                 AS avg_amount,
        COUNT(*) FILTER (WHERE status = 'COMPLETED')    AS completed,
        COUNT(*) FILTER (WHERE status = 'FAILED')       AS failed
    FROM transactions
    GROUP BY DATE(created_at)
    ORDER BY tx_date DESC;

CREATE UNIQUE INDEX ON mv_daily_transaction_summary(tx_date);

-- ─── FUNCIÓN DE AUDITORÍA (PL/pgSQL) ─────────────────────────────────────────
CREATE OR REPLACE FUNCTION fn_audit_transaction()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        INSERT INTO transaction_audit_log(transaction_id, operation, old_data, new_data)
        VALUES (NEW.id, 'INSERT', NULL, row_to_json(NEW)::jsonb);
        RETURN NEW;

    ELSIF TG_OP = 'UPDATE' THEN
        -- Solo auditar si cambió el status (evitar ruido en otros campos)
        IF OLD.status <> NEW.status THEN
            INSERT INTO transaction_audit_log(transaction_id, operation, old_data, new_data)
            VALUES (NEW.id, 'UPDATE', row_to_json(OLD)::jsonb, row_to_json(NEW)::jsonb);
        END IF;
        RETURN NEW;

    ELSIF TG_OP = 'DELETE' THEN
        INSERT INTO transaction_audit_log(transaction_id, operation, old_data, new_data)
        VALUES (OLD.id, 'DELETE', row_to_json(OLD)::jsonb, NULL);
        RETURN OLD;
    END IF;
END;
$$;

-- TRIGGER: se ejecuta automáticamente en cada operación DML
CREATE TRIGGER trg_audit_transaction
    AFTER INSERT OR UPDATE OR DELETE
    ON transactions
    FOR EACH ROW
    EXECUTE FUNCTION fn_audit_transaction();

-- ─── STORED PROCEDURE: Transferencia con SAVEPOINT ───────────────────────────
-- Demuestra TCL completo: BEGIN, SAVEPOINT, ROLLBACK TO, COMMIT
CREATE OR REPLACE PROCEDURE sp_execute_transfer(
    p_tx_id         VARCHAR(36),
    p_source_id     VARCHAR(36),
    p_target_id     VARCHAR(36),
    p_amount        NUMERIC(18,2),
    OUT p_status    VARCHAR(20),
    OUT p_message   VARCHAR(500)
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_source_balance NUMERIC(18,2);
BEGIN
    -- 1. Verificar saldo suficiente
    SELECT balance INTO v_source_balance
    FROM accounts
    WHERE id = p_source_id
    FOR UPDATE;  -- Lock pesimista para evitar race conditions

    IF v_source_balance < p_amount THEN
        p_status  := 'FAILED';
        p_message := 'Saldo insuficiente: disponible=' || v_source_balance;
        UPDATE transactions SET status = 'FAILED', error_message = p_message
        WHERE id = p_tx_id;
        RETURN;
    END IF;

    -- 2. Debitar cuenta origen
    UPDATE accounts
    SET balance = balance - p_amount,
        updated_at = NOW()
    WHERE id = p_source_id;

    -- 3. SAVEPOINT: si el acreditamiento falla, solo revertimos hasta aquí
    SAVEPOINT after_debit;

    BEGIN
        -- 4. Acreditar cuenta destino
        UPDATE accounts
        SET balance = balance + p_amount,
            updated_at = NOW()
        WHERE id = p_target_id;

        -- 5. Marcar transacción como completada
        UPDATE transactions
        SET status = 'COMPLETED', completed_at = NOW()
        WHERE id = p_tx_id;

        p_status  := 'COMPLETED';
        p_message := 'Transferencia exitosa';

    EXCEPTION WHEN OTHERS THEN
        -- Error en el acreditamiento: revertir solo hasta el SAVEPOINT
        ROLLBACK TO SAVEPOINT after_debit;

        UPDATE transactions
        SET status = 'FAILED',
            error_message = 'Error en acreditamiento: ' || SQLERRM
        WHERE id = p_tx_id;

        p_status  := 'FAILED';
        p_message := 'Error en acreditamiento: ' || SQLERRM;
    END;

EXCEPTION WHEN OTHERS THEN
    -- Error grave: revertir toda la transacción
    UPDATE transactions
    SET status = 'FAILED', error_message = SQLERRM
    WHERE id = p_tx_id;

    p_status  := 'ERROR';
    p_message := SQLERRM;
    RAISE;
END;
$$;

-- ─── TABLA: accounts (para el stored procedure) ──────────────────────────────
CREATE TABLE IF NOT EXISTS accounts (
    id          VARCHAR(36)     PRIMARY KEY,
    owner_id    VARCHAR(36)     NOT NULL,
    balance     NUMERIC(18,2)   NOT NULL DEFAULT 0 CHECK (balance >= 0),
    account_type VARCHAR(20)    NOT NULL DEFAULT 'SAVINGS',
    status      VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_accounts_owner ON accounts(owner_id);
CREATE INDEX idx_accounts_active ON accounts(status) WHERE status = 'ACTIVE';
