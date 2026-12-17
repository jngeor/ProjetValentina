package pe.valentina.inventory.catalog.domain.model.unitofmeasure;

import java.time.Instant;
import java.util.UUID;

public record UnitOfMeasure(
        UUID id,
        String code,
        String name,
        Instant createdAt,
        Instant updatedAt
) {
}
