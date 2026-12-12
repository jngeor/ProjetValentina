package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.category.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryRequest {

    @NotBlank(message = "must not be blank")
    @Size(max = 100, message = "must have at most 100 characters")
    private String name;

    @Size(max = 255, message = "must have at most 255 characters")
    private String description;

    private UUID parentCategoryId;
}
