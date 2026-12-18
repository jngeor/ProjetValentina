package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.category;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("category")
record CategoryEntity(
        @Id UUID id,
        String name,
        String description,
        UUID parentCategoryId,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
