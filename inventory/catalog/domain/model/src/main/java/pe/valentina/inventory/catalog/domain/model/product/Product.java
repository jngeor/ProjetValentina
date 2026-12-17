package pe.valentina.inventory.catalog.domain.model.product;

import java.time.Instant;
import java.util.UUID;

public record Product(
        UUID id,
        String sku,
        String name,
        String description,
        UUID categoryId,
        UUID baseUnitOfMeasureId,
        ProductType type,
        Instant createdAt,
        Instant updatedAt
) {
}
