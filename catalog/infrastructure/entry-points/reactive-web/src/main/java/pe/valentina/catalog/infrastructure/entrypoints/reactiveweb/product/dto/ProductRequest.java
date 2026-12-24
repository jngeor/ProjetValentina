package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.valentina.catalog.domain.model.product.ProductType;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductRequest {

    @NotBlank(message = "must not be blank")
    @Size(max = 30, message = "must have at most 30 characters")
    private String sku;

    @NotBlank(message = "must not be blank")
    @Size(max = 200, message = "must have at most 200 characters")
    private String name;

    @Size(max = 500, message = "must have at most 500 characters")
    private String description;

    @NotNull(message = "must not be null")
    private UUID categoryId;

    @NotNull(message = "must not be null")
    private UUID baseUnitOfMeasureId;

    /** Optional (ADR 0020); on update, leaving it out removes the brand. */
    private UUID brandId;

    @NotNull(message = "must not be null")
    private ProductType type;
}
