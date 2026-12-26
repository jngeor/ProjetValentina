package pe.valentina.catalog.domain.model.branch;

import java.time.Instant;
import java.util.UUID;

public record Branch(
        UUID id,
        String code,
        String name,
        String address,
        Instant createdAt,
        Instant updatedAt
) {
}
