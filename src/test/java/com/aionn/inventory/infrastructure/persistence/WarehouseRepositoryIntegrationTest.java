package com.aionn.inventory.infrastructure.persistence;

import com.aionn.contracts.event.IntegrationEvent;
import com.aionn.platform.infrastructure.outbox.OutboxEventStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.aionn.inventory.infrastructure.persistence.entity.WarehouseEntity;
import org.springframework.data.domain.PageRequest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the JPA repository against real PostgreSQL with the production Flyway migrations, and
 * checks that the shared outbox/inbox tables are migrated on this service's own database.
 */
@DataJpaTest
@Testcontainers
@EntityScan("com.aionn.inventory.infrastructure.persistence.entity")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class WarehouseRepositoryIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    @SuppressWarnings("resource")
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("inventory_it")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.flyway.locations", () -> "classpath:db");
    }

    @Autowired
    private com.aionn.inventory.infrastructure.persistence.repository.WarehouseRepository repository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void savesAndQueriesWarehousesOnMigratedPostgres() {
        WarehouseEntity low = WarehouseEntity.builder()
                .warehouseId("wh-1").merchantId("merch-1").address("1 Street")
                .pickupName("Pickup One").pickupPhone("0900000001").provinceCode("79")
                .districtCode("1454").wardCode("21211").priorityLevel(2).status("ACTIVE").build();
        WarehouseEntity high = WarehouseEntity.builder()
                .warehouseId("wh-2").merchantId("merch-1").address("2 Street")
                .pickupName("Pickup Two").pickupPhone("0900000002").provinceCode("79")
                .districtCode("1454").wardCode("21211").priorityLevel(5).status("ACTIVE").build();
        WarehouseEntity otherMerchant = WarehouseEntity.builder()
                .warehouseId("wh-3").merchantId("merch-2").address("3 Street")
                .pickupName("Pickup Three").pickupPhone("0900000003").provinceCode("79")
                .districtCode("1454").wardCode("21211").priorityLevel(9).status("ACTIVE").build();
        WarehouseEntity inactive = WarehouseEntity.builder()
                .warehouseId("wh-4").merchantId("merch-1").address("4 Street")
                .pickupName("Pickup Four").pickupPhone("0900000004").provinceCode("79")
                .districtCode("1454").wardCode("21211").priorityLevel(7).status("INACTIVE").build();

        repository.saveAllAndFlush(List.of(low, high, otherMerchant, inactive));

        assertThat(repository.findByMerchantIdOrderByPriorityLevelDesc("merch-1"))
                .extracting(WarehouseEntity::getWarehouseId).containsExactly("wh-4", "wh-2", "wh-1");
        assertThat(repository.countByMerchantIdAndStatus("merch-1", "ACTIVE")).isEqualTo(2);
        assertThat(repository.countByMerchantId("merch-1")).isEqualTo(3);
        assertThat(repository.searchByMerchant("merch-1", "ACTIVE", "%", PageRequest.of(0, 10))
                .getContent()).extracting(WarehouseEntity::getWarehouseId).containsExactly("wh-2", "wh-1");

        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT pickup_name, pickup_phone, address, priority_level, status "
                        + "FROM warehouses WHERE warehouse_id = ?", "wh-1");
        assertThat(stored.get("pickup_name")).isEqualTo("Pickup One");
        assertThat(stored.get("pickup_phone")).isEqualTo("0900000001");
        assertThat(stored.get("address")).isEqualTo("1 Street");
        assertThat(((Number) stored.get("priority_level")).intValue()).isEqualTo(2);
        assertThat(stored.get("status")).isEqualTo("ACTIVE");
    }

    @Test
    void outboxAndInboxTablesAreMigratedOnThisServiceDatabase() {
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        OutboxEventStore store = new OutboxEventStore(jdbcTemplate, mapper);
        SmokeEvent event = new SmokeEvent("evt-smoke", NOW);
        store.append(event);
        store.append(event);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE event_id = ?", Long.class, "evt-smoke"))
                .isEqualTo(1);
        assertThat(insertInbox("consumer-1", "evt-smoke")).isEqualTo(1);
        assertThat(insertInbox("consumer-1", "evt-smoke")).isZero();
        assertThat(insertInbox("consumer-2", "evt-smoke")).isEqualTo(1);
    }

    private int insertInbox(String consumerId, String eventId) {
        return jdbcTemplate.update(
                "INSERT INTO event_inbox (consumer_id, event_id) VALUES (?, ?) "
                        + "ON CONFLICT (consumer_id, event_id) DO NOTHING", consumerId, eventId);
    }

    private record SmokeEvent(String eventId, Instant occurredAt) implements IntegrationEvent {
    }
}
