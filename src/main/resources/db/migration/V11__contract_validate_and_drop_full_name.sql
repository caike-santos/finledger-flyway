ALTER TABLE ${flyway:defaultSchema}.accounts
    ADD CONSTRAINT chk_accounts_first_name_not_null CHECK ( first_name IS NOT NULL) NOT VALID,
    ADD CONSTRAINT chk_accounts_last_name_not_null CHECK ( last_name IS NOT NULL) NOT VALID;

ALTER TABLE ${flyway:defaultSchema}.accounts
     VALIDATE CONSTRAINT chk_accounts_first_name_not_null;

ALTER TABLE ${flyway:defaultSchema}.accounts
    VALIDATE CONSTRAINT chk_accounts_last_name_not_null;

ALTER TABLE ${flyway:defaultSchema}.accounts
    ALTER COLUMN first_name SET NOT NULL,
    ALTER COLUMN last_name SET NOT NULL;

ALTER TABLE ${flyway:defaultSchema}.accounts
    DROP CONSTRAINT chk_accounts_first_name_not_null,
    DROP CONSTRAINT chk_accounts_last_name_not_null;

ALTER TABLE ${flyway:defaultSchema}.accounts
    DROP COLUMN IF EXISTS full_name;

