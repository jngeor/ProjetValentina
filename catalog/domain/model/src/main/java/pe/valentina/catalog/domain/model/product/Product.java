package pe.valentina.catalog.domain.model.product;

import java.time.Instant;
import java.util.UUID;

/**
 * A product. {@code brandName} is read-only: the persistence adapter fills it from the brand when reading
 * (ADR 0020); it is ignored on writes.
 */
public record Product(
        UUID id,
        String sku,
        String name,
        String description,
        UUID categoryId,
        UUID baseUnitOfMeasureId,
        UUID brandId,
        String brandName,
        ProductType type,
        Instant createdAt,
        Instant updatedAt
) {
}
