package pe.valentina.inventory.catalog.domain.model.category;

import java.util.UUID;

public record Category(
        UUID id,
        String name,
        String description,
        UUID parentCategoryId
) {
}
