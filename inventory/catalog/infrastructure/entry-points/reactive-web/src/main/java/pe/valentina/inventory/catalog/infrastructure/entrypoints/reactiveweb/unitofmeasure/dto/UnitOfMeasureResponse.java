package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.dto;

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
public class UnitOfMeasureResponse {

    private UUID id;
    private String code;
    private String name;
    private Instant createdAt;
    private Instant updatedAt;
}
