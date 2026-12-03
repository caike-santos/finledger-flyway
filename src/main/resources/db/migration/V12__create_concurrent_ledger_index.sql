CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_ledger_entries_wallet_created_at ON ${flyway:defaultSchema}.ledger_entries (wallet_id, created_at DESC);

