package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.warehouse;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("warehouse")
record WarehouseEntity(
        @Id UUID id,
        UUID branchId,
        String code,
        String name,
        String address,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
