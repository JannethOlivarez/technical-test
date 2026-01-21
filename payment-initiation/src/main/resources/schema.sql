CREATE TABLE IF NOT EXISTS payment_orders (
    id VARCHAR(64) PRIMARY KEY,
    external_reference VARCHAR(70) NOT NULL,
    debtor_iban VARCHAR(34) NOT NULL,
    creditor_iban VARCHAR(34) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    currency CHAR(3) NOT NULL,
    remittance_information VARCHAR(140),
    requested_execution_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    idempotency_key VARCHAR(80),
    CONSTRAINT uq_payment_orders_external_reference UNIQUE (external_reference),
    CONSTRAINT uq_payment_orders_idempotency_key UNIQUE (idempotency_key)
);
