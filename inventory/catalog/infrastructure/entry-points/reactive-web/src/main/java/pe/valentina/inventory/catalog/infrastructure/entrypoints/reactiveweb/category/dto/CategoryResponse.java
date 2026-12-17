package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.category.dto;

import java.time.Instant;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryResponse {

    private UUID id;
    private String name;
    private String description;
    private UUID parentCategoryId;
    private Instant createdAt;
    private Instant updatedAt;
}
