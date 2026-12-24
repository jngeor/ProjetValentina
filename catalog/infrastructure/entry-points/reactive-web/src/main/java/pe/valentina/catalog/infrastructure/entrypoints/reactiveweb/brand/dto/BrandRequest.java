package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand.dto;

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
public class BrandRequest {

    @NotBlank(message = "must not be blank")
    @Size(max = 100, message = "must have at most 100 characters")
    private String name;
}
