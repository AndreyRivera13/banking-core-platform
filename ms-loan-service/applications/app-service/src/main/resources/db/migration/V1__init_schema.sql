-- ms-loan-service schema
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE loans (
    id                  VARCHAR(36)     PRIMARY KEY,
    customer_id         VARCHAR(36)     NOT NULL,
    amount              NUMERIC(18, 2)  NOT NULL,
    currency            VARCHAR(3)      NOT NULL DEFAULT 'COP',
    interest_rate       NUMERIC(8, 4)   NOT NULL DEFAULT 0,
    term_months         INT             NOT NULL,
    credit_score        INT             NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    rejection_reason    VARCHAR(500),
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_loans_customer_id ON loans(customer_id);
CREATE INDEX idx_loans_status ON loans(status);
CREATE INDEX idx_loans_customer_active ON loans(customer_id)
    WHERE status IN ('PENDING', 'APPROVED', 'DISBURSED');
