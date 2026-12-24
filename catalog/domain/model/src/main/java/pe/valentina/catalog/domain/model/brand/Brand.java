package pe.valentina.catalog.domain.model.brand;

import java.time.Instant;
import java.util.UUID;

public record Brand(
        UUID id,
        String name,
        Instant createdAt,
        Instant updatedAt
) {
}
