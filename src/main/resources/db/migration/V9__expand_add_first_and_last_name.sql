ALTER TABLE ${flyway:defaultSchema}.accounts
    ADD COLUMN IF NOT EXISTS first_name VARCHAR(120),
    ADD COLUMN IF NOT EXISTS last_name VARCHAR(120);
