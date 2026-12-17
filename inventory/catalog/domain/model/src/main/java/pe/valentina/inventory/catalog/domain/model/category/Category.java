package pe.valentina.inventory.catalog.domain.model.category;

import java.time.Instant;
import java.util.UUID;

public record Category(
        UUID id,
        String name,
        String description,
        UUID parentCategoryId,
        Instant createdAt,
        Instant updatedAt
) {
}
