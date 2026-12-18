package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.unitofmeasure;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("unit_of_measure")
record UnitOfMeasureEntity(
        @Id UUID id,
        String code,
        String name,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
