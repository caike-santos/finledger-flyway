CREATE TABLE tenant_wallets (
    id UUID PRIMARY KEY,
    balance_cents BIGINT NOT NULL DEFAULT 0
);
