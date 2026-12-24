package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.dto;

import java.time.Instant;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.valentina.catalog.domain.model.product.ProductType;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse {

    private UUID id;
    private String sku;
    private String name;
    private String displayName;
    private String description;
    private UUID categoryId;
    private UUID baseUnitOfMeasureId;
    private UUID brandId;
    private ProductType type;
    private Instant createdAt;
    private Instant updatedAt;
}
