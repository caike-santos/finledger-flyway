package com.finledger;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationInfoService;
import org.flywaydb.core.api.MigrationState;
import org.flywaydb.core.api.exception.FlywayValidateException;
import org.flywaydb.core.api.output.ValidateResult;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


@Testcontainers
class FlywayProductionLabsIT {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
            DockerImageName.parse("postgres:17-alpine")
    );

    @Test
    void lab1_baselineOnLegacyDatabaseShouldSkipV1AndApplyV2() throws Exception {
        String schema = "lab_baseline";

        // Simula um banco legado que JÁ existia antes da adoção do Flyway:
        executeSql("CREATE SCHEMA " + schema);
        executeSql("CREATE TABLE " + schema + ".legacy_accounts (id UUID PRIMARY KEY, email VARCHAR(255) NOT NULL)");

        Flyway flywayWithoutBaseline = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/labs/baseline")
                .schemas(schema)
                .load();

        assertThatThrownBy(flywayWithoutBaseline::migrate).isInstanceOf(FlywayException.class);

        Flyway flywayWithBaseline = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/labs/baseline")
                .schemas(schema)
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .baselineDescription("Legacy FinLedger snapshot")
                .load();

        flywayWithBaseline.migrate();

        MigrationInfoService info = flywayWithBaseline.info();

        assertThat(info.current().getVersion().getVersion()).isEqualTo("2");

        assertThat(info.applied())
                .anySatisfy(migration -> {
                    assertThat(migration.getVersion().getVersion()).isEqualTo("1");
                    assertThat(migration.getState()).isEqualTo(MigrationState.BASELINE);
                });
    }

    @Test
    void lab2_outOfOrderMigrationShouldFailByDefaultAndSucceedWhenEnabled() {
        String schema = "lab_outoforder";

        // Passo 1 (Branch B em produção): aplica V1 e V3 (sem V2!)
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas(schema)
                .defaultSchema(schema)
                .createSchemas(true)
                .locations("classpath:db/labs/outoforder_step1")
                .load()
                .migrate();

        Flyway flywayOutOfOrderFalse = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas(schema)
                .defaultSchema(schema)
                .createSchemas(true)
                .locations("classpath:db/labs/outoforder_step2")
                .outOfOrder(false)
                .load();

        assertThatThrownBy(flywayOutOfOrderFalse::migrate).isInstanceOf(FlywayValidateException.class);

        Flyway flywayOutOfOrderTrue = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas(schema)
                .defaultSchema(schema)
                .createSchemas(true)
                .locations("classpath:db/labs/outoforder_step2")
                .outOfOrder(true)
                .load();
        flywayOutOfOrderTrue.migrate();

        MigrationInfoService info = flywayOutOfOrderTrue.info();

        assertThat(info.applied())
                .anySatisfy(migration -> {
                    assertThat(migration.getVersion().getVersion()).isEqualTo("2");
                    assertThat(migration.getState()).isEqualTo(MigrationState.OUT_OF_ORDER);
                });
    }

    @Test
    void lab3_checksumMismatchShouldFailValidationUntilRepaired() {
        String schema = "lab_repair";

        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas(schema)
                .defaultSchema(schema)
                .createSchemas(true)
                .locations("classpath:db/labs/repair_v1_original")
                .load()
                .migrate();

        Flyway flywayV1Modified = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas(schema)
                .defaultSchema(schema)
                .createSchemas(true)
                .locations("classpath:db/labs/repair_v1_modified")
                .load();

        ValidateResult resultBefore = flywayV1Modified.validateWithResult();
        assertThat(resultBefore.validationSuccessful).isFalse();

        flywayV1Modified.repair();
        ValidateResult resultAfter = flywayV1Modified.validateWithResult();
        assertThat(resultAfter.validationSuccessful).isTrue();
    }

    @Test
    void lab4_multiTenancySchemaPerTenantShouldMigrateIsolatedSchemas() throws Exception{
        List<String> tenants = List.of("tenant_alpha", "tenant_beta");

        for(String tenant : tenants) {
            Flyway.configure()
                    .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .schemas(tenant)
                    .defaultSchema(tenant)
                    .createSchemas(true)
                    .locations("classpath:db/labs/multitenant")
                    .load()
                    .migrate();
        }
        for (String tenant : tenants) {
            assertThat(tableExists(tenant, "tenant_wallets")).isTrue();
            assertThat(tableExists(tenant, "flyway_schema_history")).isTrue();
        }
    }

    private void executeSql(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }
    }

    private boolean tableExists(String schema, String tableName) throws Exception {
        try (Connection conn = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             var ps = conn.prepareStatement(
                     "SELECT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = ? AND table_name = ?)")) {
            ps.setString(1, schema);
            ps.setString(2, tableName);
            try (var rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        }
    }
}
