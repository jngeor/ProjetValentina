package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.branch.dto;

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
public class BranchResponse {

    private UUID id;
    private String code;
    private String name;
    private String address;
    private Instant createdAt;
    private Instant updatedAt;
}
