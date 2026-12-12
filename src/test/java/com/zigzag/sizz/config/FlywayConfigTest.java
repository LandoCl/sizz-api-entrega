package com.zigzag.sizz.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;

import static org.mockito.Mockito.*;

class FlywayConfigTest {

    @Test
    void flywayMigrationStrategyCallsRepairBeforeMigrate() {
        FlywayConfig config = new FlywayConfig();
        FlywayMigrationStrategy strategy = config.flywayMigrationStrategy();

        Flyway flyway = mock(Flyway.class);
        strategy.migrate(flyway);

        InOrder inOrder = inOrder(flyway);
        inOrder.verify(flyway).repair();
        inOrder.verify(flyway).migrate();
    }
}
