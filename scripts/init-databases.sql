-- =============================================================================
-- banking-core-platform — Inicialización de bases de datos
-- Se ejecuta automáticamente al levantar el contenedor de PostgreSQL
-- =============================================================================

CREATE DATABASE ms_account_db;
CREATE DATABASE ms_transaction_db;
CREATE DATABASE ms_loan_db;

-- Conectar a cada BD y crear extensiones necesarias
\connect ms_account_db
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

\connect ms_transaction_db
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

\connect ms_loan_db
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";
