package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.brand;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("brand")
record BrandEntity(
        @Id UUID id,
        String name,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
