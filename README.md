# Aionn Inventory Service

Inventory and warehouse microservice for the Aionn platform, built with Java 21 and Spring Boot 4.1.2. It owns warehouses, stock levels per SKU/warehouse, stock reservations, stock transfers, and adjustment/audit history. It does not own products, prices, orders, shipments, or merchant accounts; those stay behind shared contract ports and integration events.

## Architecture

The service exposes REST APIs under `/api/v1/inventory/**` on port `8083` and internal contract RPC endpoints under `/internal/rpc/inventory/**` for other services. State lives in PostgreSQL (`aionn_inventory`) and a Kafka outbox topic; there are no external provider integrations.

```mermaid
flowchart LR
    Client["Clients via gateway"] --> API["aionn-inventory-service :8083"]
    Other["Other services"] -->|"/internal/rpc/inventory/**"| API

    API --> App["Application services / use cases"]

    App --> PG[("PostgreSQL · aionn_inventory")]
    App --> Kafka["Kafka · aionn.inventory.inventory-events.v1"]
    App --> Catalog["aionn-catalog-service"]
    App --> Ordering["aionn-ordering-service"]
    App --> Shipping["aionn-shipping-service"]
```

Service map:

- `aionn-inventory-service` (`SERVER_PORT`, default `8083`): REST API for inventory/warehouse operations plus internal contract RPC.
- PostgreSQL database `aionn_inventory` (Flyway `V3.0`): warehouses, inventory items, stock transfers, stock reservations, stock adjustments.
- Kafka topic `aionn.inventory.inventory-events.v1`: inventory integration events published through the transactional outbox.
- Inbound contract ports exposed through internal RPC: `InventoryStockReservationPort` (reserve/commit/release for ordering), `InventoryRestockPort`, `InventoryReadinessPort`, `StockAvailabilityQueryPort`, `WarehousePickupQueryPort`, `WarehouseSelectorPort`.
- Outbound contract calls: catalog (`MerchantQueryPort`, `MerchantDirectoryQueryPort`, `MerchantOwnershipVerifierPort`), ordering (`OrderQueryPort` for active-order checks), shipping (`WarehouseAddressValidationPort` for pickup address validation).
- Consumed integration events: `MerchantActivatedIntegrationEvent`, `MerchantSuspendedIntegrationEvent`, `MerchantClosedIntegrationEvent` (catalog → warehouse lifecycle sync).

## What it does

- **Warehouses:** create a warehouse with pickup address, update address, change status (`ACTIVE`/`INACTIVE`/`SUSPENDED`), adjust priority, suspend/lift suspension, get warehouse, list/count owned warehouses, and admin listing across merchants. Merchant suspension/closure suspends all its warehouses; merchant activation lifts suspensions.
- **Inventory items:** initialize stock per SKU/warehouse, configure safety stock, track batch and expiry, record manual adjustments (`MANUAL_INCREASE`, `MANUAL_DECREASE`, `DAMAGED`, `OUTBOUND`, `TRANSFER_OUT`, etc.), emergency lock/unlock, record inventory audit entries, and query item or warehouse/admin totals and low-stock lists.
- **Reservations:** reserve stock for an order/SKU, commit, release, list and get reservations. Failed reservations emit failure events; commit/release drive stock movements and events. Expired reservations are auto-released by a scheduled worker unless the related order is still active (`PENDING`, `APPROVED`, `PREPARING`, `SHIPPED`).
- **Transfers:** initiate, complete, and cancel stock transfers between warehouses, with `TRANSFER_OUT`/`TRANSFER_IN` adjustments and replenishment events.
- **Safety stock and alerts:** breaching safety stock emits `SafetyStockBreachedIntegrationEvent` addressed to the owning merchant; manual increases and transfer-ins emit `StockReplenishedIntegrationEvent` so catalog can notify back-in-stock subscribers.

## API surface

All REST responses use the shared `ApiResponse<T>` envelope. Protected endpoints require a valid `Authorization: Bearer <access token>`; admin endpoints enforce role authorities.

| Route group | Purpose |
| --- | --- |
| `/api/v1/inventory/warehouses` | Create/address/status/priority/suspend/lift warehouse, get, owned lists/stats, admin list. |
| `/api/v1/inventory/items` | Initialize stock, safety stock, batch-expiry, manual adjustment, emergency lock/unlock, audit, per-SKU/warehouse queries, merchant/admin low-stock, stats. |
| `/api/v1/inventory/reservations` | Reserve, commit, release, list and get stock reservations. |
| `/api/v1/inventory/transfers` | Initiate, complete, cancel, list and get stock transfers. |
| `/internal/rpc/inventory/**` | Internal contract RPC for ordering/shipping/catalog; blocked from outside by the gateway. |

## Data and messaging

Flyway `V3.0__init_inventory_schema.sql` creates `warehouses`, `inventory_items`, `stock_transfers`, `stock_reservations`, and `stock_adjustments`.

Integration events published to Kafka through the outbox: `StockReservedIntegrationEvent`, `StockReservationFailedIntegrationEvent`, `StockCommittedIntegrationEvent`, `StockReleasedIntegrationEvent`, `StockReplenishedIntegrationEvent` (manual increase and transfer-in), and `SafetyStockBreachedIntegrationEvent`. Consumed events: catalog merchant lifecycle events sync warehouse status; the auto-release scheduler reads order state through `OrderQueryPort` instead of consuming order events.

## Background jobs

Scheduled jobs use ShedLock so only one instance runs each task:

| Job | Schedule | Purpose |
| --- | --- | --- |
| Reservation auto-release | Fixed delay, default `30000ms`, batch `100` | Find expired reservations and release them unless the linked order is still active; emits `StockReleased` events. Controlled by `INVENTORY_RESERVATION_AUTORELEASE_ENABLED`. |

## Configuration

Secrets are supplied through environment variables (local `envs/inventory.env`; Kubernetes `aionn-runtime` plus `aionn-db-inventory`). Never commit real values.

| Variable | Default | Purpose |
| --- | --- | --- |
| `SERVER_PORT` | `8083` | HTTP port. |
| `POSTGRES_HOST`, `POSTGRES_LOCAL_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | `localhost`, `5432`, `aionn_inventory`, `postgres`, `postgres` | Inventory database connection. |
| `DB_POOL_MAX_SIZE`, `DB_POOL_MIN_IDLE` | `10`, `2` | Hikari pool bounds. |
| `REDIS_HOST`, `REDIS_LOCAL_PORT`, `REDIS_PASSWORD` | `localhost`, `6379`, empty | Standard platform Redis connection (shared configuration). |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | unset | Kafka bootstrap servers; enables outbox publishing when set. |
| `EUREKA_CLIENT_ENABLED`, `EUREKA_URL` | `true`, `http://localhost:8761/eureka/` | Eureka discovery in local Compose; Kubernetes disables it and uses Service DNS. |
| `INVENTORY_RESERVATION_DEFAULT_TTL_SECONDS` | `900` | Default reservation TTL (seconds). |
| `INVENTORY_RESERVATION_AUTORELEASE_ENABLED` | `true` | Enable the auto-release scheduler. |
| `INVENTORY_RESERVATION_AUTORELEASE_DELAY_MS`, `INVENTORY_RESERVATION_AUTORELEASE_BATCH_SIZE` | `30000`, `100` | Auto-release sweep interval and batch size. |
| `SCHEDULER_POOL_SIZE` | `8` | Scheduling thread pool. |
| `OTEL_EXPORTER_OTLP_TRACES_ENDPOINT`, `OTEL_TRACES_SAMPLER_PROBABILITY` | `http://localhost:4318/v1/traces`, `1.0` | OpenTelemetry trace export. |

## Development

Requires Java 21 and a working Docker-compatible container runtime (`ServiceContextSmokeTest` starts PostgreSQL and Redis with Testcontainers). Tests use JUnit 5, Spring slices, and shared test support. The build resolves `com.aionn.platform:shared-*` artifacts from GitHub Packages or `mavenLocal`; set `GITHUB_ACTOR` and `GITHUB_TOKEN` (or Gradle properties `gpr.user`/`gpr.key`) before building a clean checkout, or install the shared artifacts to `mavenLocal`.

```bash
chmod +x ./gradlew
./gradlew test
./gradlew bootRun
./gradlew bootJar
```

Build and run the container image (the Dockerfile copies the already-built boot jar). The example joins the workspace Compose network `aionn_default` (project name `aionn`) so `postgres-inventory`, `redis`, `kafka`, and other service names resolve; start the Compose dependencies first and set the placeholder values locally:

```bash
chmod +x ./gradlew
export POSTGRES_PASSWORD='change-me'
export REDIS_PASSWORD='redis'
./gradlew bootJar
docker build -t aionn-inventory-service .
docker run --rm -p 8083:8083 --network aionn_default \
  -e POSTGRES_HOST=postgres-inventory \
  -e POSTGRES_USER=aionn_inventory_app \
  -e POSTGRES_PASSWORD="$POSTGRES_PASSWORD" \
  -e REDIS_HOST=redis \
  -e REDIS_PASSWORD="$REDIS_PASSWORD" \
  -e EUREKA_URL=http://aionn-discovery:8761/eureka/ \
  -e SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092 \
  aionn-inventory-service
```

In the workspace Docker Compose stack, start it with `infra/scripts/start-local.ps1`; the service connects to `postgres-inventory`, Redis, Eureka, and Kafka, and reads optional overrides from `envs/inventory.env`. Local demo inventory can be seeded with `infra/scripts/seed-demo.ps1` (includes the demo warehouse aligned to the catalog demo merchant). In Kubernetes, `aionn-infra` runs `aionn-inventory-service` as one Deployment with startup/readiness/liveness probes on `/actuator/health*`.
