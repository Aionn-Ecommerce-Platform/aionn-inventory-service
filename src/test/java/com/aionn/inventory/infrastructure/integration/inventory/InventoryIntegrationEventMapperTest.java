package com.aionn.inventory.infrastructure.integration.inventory;

import com.aionn.contracts.event.inventory.SafetyStockBreachedIntegrationEvent;
import com.aionn.contracts.event.inventory.StockCommittedIntegrationEvent;
import com.aionn.contracts.event.inventory.StockReleasedIntegrationEvent;
import com.aionn.contracts.event.inventory.StockReservationFailedIntegrationEvent;
import com.aionn.contracts.event.inventory.StockReservedIntegrationEvent;
import com.aionn.inventory.domain.event.InventoryItemEvents;
import com.aionn.inventory.domain.event.StockReservationEvents;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryIntegrationEventMapperTest {

    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");
    private static final Instant EXPIRES = NOW.plusSeconds(900);

    private final InventoryIntegrationEventMapper mapper = new InventoryIntegrationEventMapper();

    @Test
    void stockReservedIsMappedWithReservationDetails() {
        StockReservedIntegrationEvent event = mapper.toIntegrationEvent(new StockReservationEvents.StockReserved(
                "R1", "S1", "W1", "O1", 2, EXPIRES, NOW));

        assertThat(event.eventId()).isNotBlank();
        assertThat(event.reservationId()).isEqualTo("R1");
        assertThat(event.skuId()).isEqualTo("S1");
        assertThat(event.warehouseId()).isEqualTo("W1");
        assertThat(event.orderId()).isEqualTo("O1");
        assertThat(event.quantity()).isEqualTo(2);
        assertThat(event.expiresAt()).isEqualTo(EXPIRES);
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void stockReservationFailedIsMappedWithTheReason() {
        StockReservationFailedIntegrationEvent event = mapper.toIntegrationEvent(
                new StockReservationEvents.StockReservationFailed("R2", "S1", "W1", "O1", 4, "out-of-stock", NOW));

        assertThat(event.eventId()).isNotBlank();
        assertThat(event.orderId()).isEqualTo("O1");
        assertThat(event.skuId()).isEqualTo("S1");
        assertThat(event.warehouseId()).isEqualTo("W1");
        assertThat(event.quantity()).isEqualTo(4);
        assertThat(event.reason()).isEqualTo("out-of-stock");
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void stockCommittedIsMapped() {
        StockCommittedIntegrationEvent event = mapper.toIntegrationEvent(
                new StockReservationEvents.StockCommitted("R3", "S1", "W1", "O1", 1, NOW));

        assertThat(event.eventId()).isNotBlank();
        assertThat(event.reservationId()).isEqualTo("R3");
        assertThat(event.skuId()).isEqualTo("S1");
        assertThat(event.warehouseId()).isEqualTo("W1");
        assertThat(event.orderId()).isEqualTo("O1");
        assertThat(event.quantity()).isEqualTo(1);
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void stockReleasedIsMappedWithTheReason() {
        StockReleasedIntegrationEvent event = mapper.toIntegrationEvent(
                new StockReservationEvents.StockReleased("R4", "S1", "W1", "O1", 2, "order-cancelled", NOW));

        assertThat(event.eventId()).isNotBlank();
        assertThat(event.reservationId()).isEqualTo("R4");
        assertThat(event.skuId()).isEqualTo("S1");
        assertThat(event.warehouseId()).isEqualTo("W1");
        assertThat(event.orderId()).isEqualTo("O1");
        assertThat(event.quantity()).isEqualTo(2);
        assertThat(event.reason()).isEqualTo("order-cancelled");
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void safetyStockBreachedIsMappedWithMerchantAndQuantities() {
        SafetyStockBreachedIntegrationEvent event = mapper.toIntegrationEvent("M1",
                new InventoryItemEvents.SafetyStockBreached("S1", "W1", 1, 5, NOW));

        assertThat(event.eventId()).isNotBlank();
        assertThat(event.merchantId()).isEqualTo("M1");
        assertThat(event.skuId()).isEqualTo("S1");
        assertThat(event.warehouseId()).isEqualTo("W1");
        assertThat(event.availableQty()).isEqualTo(1);
        assertThat(event.safetyStockQty()).isEqualTo(5);
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }
}
