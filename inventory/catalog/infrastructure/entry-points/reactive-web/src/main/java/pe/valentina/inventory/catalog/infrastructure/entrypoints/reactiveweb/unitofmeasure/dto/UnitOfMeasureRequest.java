package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.dto;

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
public class UnitOfMeasureRequest {

    @NotBlank(message = "must not be blank")
    @Size(max = 10, message = "must have at most 10 characters")
    private String code;

    @NotBlank(message = "must not be blank")
    @Size(max = 100, message = "must have at most 100 characters")
    private String name;
}
