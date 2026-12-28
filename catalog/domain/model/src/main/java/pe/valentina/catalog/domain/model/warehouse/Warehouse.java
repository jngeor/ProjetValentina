package pe.valentina.catalog.domain.model.warehouse;

import java.time.Instant;
import java.util.UUID;

public record Warehouse(
        UUID id,
        UUID branchId,
        String code,
        String name,
        String address,
        Instant createdAt,
        Instant updatedAt
) {
}
