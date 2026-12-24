package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.product;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import pe.valentina.catalog.domain.model.product.ProductType;

@Table("product")
record ProductEntity(
        @Id UUID id,
        String sku,
        String name,
        String description,
        UUID categoryId,
        UUID baseUnitOfMeasureId,
        UUID brandId,
        ProductType type,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
