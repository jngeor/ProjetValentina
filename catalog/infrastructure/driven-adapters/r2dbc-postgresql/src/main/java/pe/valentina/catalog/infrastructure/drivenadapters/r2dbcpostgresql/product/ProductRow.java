package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.product;

import java.time.Instant;
import java.util.UUID;

import pe.valentina.catalog.domain.model.product.ProductType;

/**
 * Read model of a product: the {@code product} columns plus the name of its brand, taken with a LEFT JOIN
 * (ADR 0020). Writes still use {@link ProductEntity}.
 */
record ProductRow(
        UUID id,
        String sku,
        String name,
        String description,
        UUID categoryId,
        UUID baseUnitOfMeasureId,
        UUID brandId,
        String brandName,
        ProductType type,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
