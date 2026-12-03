package com.finledger;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class FlywaySchemaValidationIT {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void allOfficialMigrationsShouldApplyCleanlyAndValidate() {
        var validation = flyway.validateWithResult();
        assertThat(validation.validationSuccessful).isTrue();

        var info = flyway.info();
        assertThat(info.pending()).isEmpty();
        assertThat(info.current().getVersion().getVersion()).isEqualTo("12");

        assertThat(info.applied())
                .extracting(MigrationInfo::getScript)
                .noneMatch(script -> script.contains("R__dev_seed_accounts.sql"));
    }

    @Test
    void officialPlansAndDefaultFeePlaceholderShouldExist() {
        Integer plansCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM plans",
                Integer.class
        );

        assertThat(plansCount).isEqualTo(3);
        String defaultFeeBps = jdbcTemplate.queryForObject(
                "SELECT setting_value FROM platform_settings where setting_key = ?",
                String.class,
                "default_fee_bps"
        );
        assertThat(defaultFeeBps).isEqualTo("250");
    }

    @Test
    void auditSchemaViewAndConcurrentIndexShouldBeValid() {
        Integer auditLogCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit.wallet_audit_log",
                Integer.class
        );
        assertThat(auditLogCount).isZero();

        Integer balanceSummaryCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM vw_wallet_balance_summary",
                Integer.class
        );
        assertThat(balanceSummaryCount).isZero();
        Boolean indexIsValid = jdbcTemplate.queryForObject(
                """
                SELECT i.indisvalid
                FROM pg_index i
                JOIN pg_class c ON c.oid = i.indexrelid
                WHERE c.relname = 'idx_ledger_entries_wallet_created_at'
                """,
                Boolean.class
        );
        assertThat(indexIsValid).isTrue();
    }
}
