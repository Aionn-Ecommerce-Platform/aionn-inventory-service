package com.aionn.inventory.infrastructure.persistence.mapper;

import com.aionn.inventory.domain.model.InventoryItem;
import com.aionn.inventory.domain.model.StockAdjustment;
import com.aionn.inventory.domain.model.StockReservation;
import com.aionn.inventory.domain.model.StockTransfer;
import com.aionn.inventory.domain.model.Warehouse;
import com.aionn.inventory.domain.valueobject.AdjustmentType;
import com.aionn.inventory.domain.valueobject.InventoryItemKey;
import com.aionn.inventory.domain.valueobject.ReservationStatus;
import com.aionn.inventory.domain.valueobject.StockTransferStatus;
import com.aionn.inventory.domain.valueobject.WarehouseStatus;
import com.aionn.inventory.infrastructure.persistence.entity.InventoryItemEntity;
import com.aionn.inventory.infrastructure.persistence.entity.StockAdjustmentEntity;
import com.aionn.inventory.infrastructure.persistence.entity.StockReservationEntity;
import com.aionn.inventory.infrastructure.persistence.entity.StockTransferEntity;
import com.aionn.inventory.infrastructure.persistence.entity.WarehouseEntity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DomainMappersTest {

    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(3600);

    @Test
    void warehouseMapperConvertsBothWays() {
        WarehouseDomainMapper mapper = new WarehouseDomainMapper();
        WarehouseEntity entity = mock(WarehouseEntity.class);
        when(entity.getWarehouseId()).thenReturn("W1");
        when(entity.getMerchantId()).thenReturn("M1");
        when(entity.getAddress()).thenReturn("1 Street");
        when(entity.getPickupName()).thenReturn("Pickup");
        when(entity.getPickupPhone()).thenReturn("0900000001");
        when(entity.getProvinceCode()).thenReturn("79");
        when(entity.getDistrictCode()).thenReturn("1454");
        when(entity.getWardCode()).thenReturn("21211");
        when(entity.getPriorityLevel()).thenReturn(2);
        when(entity.getStatus()).thenReturn("ACTIVE");
        when(entity.getCreatedAt()).thenReturn(NOW);
        when(entity.getUpdatedAt()).thenReturn(LATER);

        Warehouse warehouse = mapper.toDomain(entity);

        assertThat(warehouse.getWarehouseId()).isEqualTo("W1");
        assertThat(warehouse.getMerchantId()).isEqualTo("M1");
        assertThat(warehouse.getStatus()).isEqualTo(WarehouseStatus.ACTIVE);
        assertThat(warehouse.getPriorityLevel()).isEqualTo(2);

        Warehouse domain = mock(Warehouse.class);
        when(domain.getWarehouseId()).thenReturn("W1");
        when(domain.getMerchantId()).thenReturn("M1");
        when(domain.getAddress()).thenReturn("1 Street");
        when(domain.getPickupName()).thenReturn("Pickup");
        when(domain.getPickupPhone()).thenReturn("0900000001");
        when(domain.getProvinceCode()).thenReturn("79");
        when(domain.getDistrictCode()).thenReturn("1454");
        when(domain.getWardCode()).thenReturn("21211");
        when(domain.getPriorityLevel()).thenReturn(2);
        when(domain.getStatus()).thenReturn(WarehouseStatus.SUSPENDED);

        WarehouseEntity created = mapper.toEntity(domain, null);
        assertThat(created.getWarehouseId()).isEqualTo("W1");
        assertThat(created.getStatus()).isEqualTo("SUSPENDED");
        assertThat(created.getAddress()).isEqualTo("1 Street");

        WarehouseEntity existing = mock(WarehouseEntity.class);
        WarehouseEntity updated = mapper.toEntity(domain, existing);
        assertThat(updated).isSameAs(existing);
        verify(existing).setStatus("SUSPENDED");
        verify(existing).setMerchantId("M1");
    }

    @Test
    void stockTransferMapperConvertsBothWays() {
        StockTransferDomainMapper mapper = new StockTransferDomainMapper();
        StockTransferEntity entity = mock(StockTransferEntity.class);
        when(entity.getTransferId()).thenReturn("T1");
        when(entity.getMerchantId()).thenReturn("M1");
        when(entity.getFromWarehouseId()).thenReturn("W1");
        when(entity.getToWarehouseId()).thenReturn("W2");
        when(entity.getSkuId()).thenReturn("S1");
        when(entity.getQty()).thenReturn(3);
        when(entity.getStatus()).thenReturn("COMPLETED");
        when(entity.getInitiatedAt()).thenReturn(NOW);
        when(entity.getCompletedAt()).thenReturn(LATER);
        when(entity.getCancelledAt()).thenReturn(null);

        StockTransfer transfer = mapper.toDomain(entity);

        assertThat(transfer.getTransferId()).isEqualTo("T1");
        assertThat(transfer.getStatus()).isEqualTo(StockTransferStatus.COMPLETED);
        assertThat(transfer.getQty()).isEqualTo(3);

        StockTransfer domain = mock(StockTransfer.class);
        when(domain.getTransferId()).thenReturn("T1");
        when(domain.getMerchantId()).thenReturn("M1");
        when(domain.getFromWarehouseId()).thenReturn("W1");
        when(domain.getToWarehouseId()).thenReturn("W2");
        when(domain.getSkuId()).thenReturn("S1");
        when(domain.getQty()).thenReturn(3);
        when(domain.getStatus()).thenReturn(StockTransferStatus.INITIATED);
        when(domain.getInitiatedAt()).thenReturn(NOW);

        StockTransferEntity created = mapper.toEntity(domain, null);
        assertThat(created.getTransferId()).isEqualTo("T1");
        assertThat(created.getStatus()).isEqualTo("INITIATED");
        assertThat(created.getQty()).isEqualTo(3);

        StockTransferEntity existing = mock(StockTransferEntity.class);
        assertThat(mapper.toEntity(domain, existing)).isSameAs(existing);
        verify(existing).setStatus("INITIATED");
    }

    @Test
    void stockReservationMapperConvertsBothWays() {
        StockReservationDomainMapper mapper = new StockReservationDomainMapper();
        StockReservationEntity entity = mock(StockReservationEntity.class);
        when(entity.getReservationId()).thenReturn("R1");
        when(entity.getSkuId()).thenReturn("S1");
        when(entity.getWarehouseId()).thenReturn("W1");
        when(entity.getOrderId()).thenReturn("O1");
        when(entity.getQty()).thenReturn(2);
        when(entity.getStatus()).thenReturn("RESERVED");
        when(entity.getReservedAt()).thenReturn(NOW);
        when(entity.getExpiresAt()).thenReturn(LATER);
        when(entity.getDecidedAt()).thenReturn(null);

        StockReservation reservation = mapper.toDomain(entity);

        assertThat(reservation.getReservationId()).isEqualTo("R1");
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reservation.getOrderId()).isEqualTo("O1");

        StockReservation domain = mock(StockReservation.class);
        when(domain.getReservationId()).thenReturn("R1");
        when(domain.getSkuId()).thenReturn("S1");
        when(domain.getWarehouseId()).thenReturn("W1");
        when(domain.getOrderId()).thenReturn("O1");
        when(domain.getQty()).thenReturn(2);
        when(domain.getStatus()).thenReturn(ReservationStatus.COMMITTED);
        when(domain.getReservedAt()).thenReturn(NOW);
        when(domain.getExpiresAt()).thenReturn(LATER);
        when(domain.getDecidedAt()).thenReturn(LATER);

        StockReservationEntity created = mapper.toEntity(domain, null);
        assertThat(created.getReservationId()).isEqualTo("R1");
        assertThat(created.getStatus()).isEqualTo("COMMITTED");
        assertThat(created.getDecidedAt()).isEqualTo(LATER);

        StockReservationEntity existing = mock(StockReservationEntity.class);
        assertThat(mapper.toEntity(domain, existing)).isSameAs(existing);
        verify(existing).setStatus("COMMITTED");
    }

    @Test
    void stockAdjustmentMapperConvertsBothWays() {
        StockAdjustmentDomainMapper mapper = new StockAdjustmentDomainMapper();
        StockAdjustmentEntity entity = mock(StockAdjustmentEntity.class);
        when(entity.getAdjId()).thenReturn("A1");
        when(entity.getSkuId()).thenReturn("S1");
        when(entity.getWarehouseId()).thenReturn("W1");
        when(entity.getQty()).thenReturn(5);
        when(entity.getType()).thenReturn("MANUAL_INCREASE");
        when(entity.getReason()).thenReturn("restock");
        when(entity.getOrderId()).thenReturn(null);
        when(entity.getOccurredAt()).thenReturn(NOW);

        StockAdjustment adjustment = mapper.toDomain(entity);

        assertThat(adjustment.getAdjId()).isEqualTo("A1");
        assertThat(adjustment.getType()).isEqualTo(AdjustmentType.MANUAL_INCREASE);
        assertThat(adjustment.getQty()).isEqualTo(5);

        StockAdjustment domain = mock(StockAdjustment.class);
        when(domain.getAdjId()).thenReturn("A1");
        when(domain.getSkuId()).thenReturn("S1");
        when(domain.getWarehouseId()).thenReturn("W1");
        when(domain.getQty()).thenReturn(5);
        when(domain.getType()).thenReturn(AdjustmentType.DAMAGED);
        when(domain.getReason()).thenReturn("broken");
        when(domain.getOrderId()).thenReturn("O1");
        when(domain.getOccurredAt()).thenReturn(NOW);

        StockAdjustmentEntity created = mapper.toEntity(domain);
        assertThat(created.getAdjId()).isEqualTo("A1");
        assertThat(created.getType()).isEqualTo("DAMAGED");
        assertThat(created.getReason()).isEqualTo("broken");
    }

    @Test
    void inventoryItemMapperConvertsBothWays() {
        InventoryItemDomainMapper mapper = new InventoryItemDomainMapper();
        InventoryItemEntity entity = mock(InventoryItemEntity.class);
        InventoryItemEntity.InventoryItemId id = mock(InventoryItemEntity.InventoryItemId.class);
        when(id.getSkuId()).thenReturn("S1");
        when(id.getWarehouseId()).thenReturn("W1");
        when(entity.getId()).thenReturn(id);
        when(entity.getPhysicalQty()).thenReturn(10);
        when(entity.getAvailableQty()).thenReturn(8);
        when(entity.getSafetyStockQty()).thenReturn(2);
        when(entity.isLocked()).thenReturn(false);
        when(entity.getBatchNo()).thenReturn("B1");
        when(entity.getExpiryDate()).thenReturn(LocalDate.of(2027, 1, 1));
        when(entity.getCreatedAt()).thenReturn(NOW);
        when(entity.getUpdatedAt()).thenReturn(LATER);

        InventoryItem item = mapper.toDomain(entity);

        assertThat(item.getKey().skuId()).isEqualTo("S1");
        assertThat(item.getKey().warehouseId()).isEqualTo("W1");
        assertThat(item.getPhysicalQty()).isEqualTo(10);
        assertThat(item.getAvailableQty()).isEqualTo(8);
        assertThat(item.isLocked()).isFalse();

        InventoryItem domain = mock(InventoryItem.class);
        InventoryItemKey key = mock(InventoryItemKey.class);
        when(key.skuId()).thenReturn("S1");
        when(key.warehouseId()).thenReturn("W1");
        when(domain.getKey()).thenReturn(key);
        when(domain.getPhysicalQty()).thenReturn(10);
        when(domain.getAvailableQty()).thenReturn(8);
        when(domain.getSafetyStockQty()).thenReturn(2);
        when(domain.isLocked()).thenReturn(true);
        when(domain.getBatchNo()).thenReturn("B1");
        when(domain.getExpiryDate()).thenReturn(LocalDate.of(2027, 1, 1));

        InventoryItemEntity created = mapper.toEntity(domain, null);
        assertThat(created.getId().getSkuId()).isEqualTo("S1");
        assertThat(created.getId().getWarehouseId()).isEqualTo("W1");
        assertThat(created.getPhysicalQty()).isEqualTo(10);
        assertThat(created.isLocked()).isTrue();

        InventoryItemEntity existing = mock(InventoryItemEntity.class);
        assertThat(mapper.toEntity(domain, existing)).isSameAs(existing);
        verify(existing).setAvailableQty(8);
    }
}
