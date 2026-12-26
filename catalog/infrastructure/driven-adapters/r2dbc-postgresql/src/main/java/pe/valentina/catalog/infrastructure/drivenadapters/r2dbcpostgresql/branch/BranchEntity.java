package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.branch;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("branch")
record BranchEntity(
        @Id UUID id,
        String code,
        String name,
        String address,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
