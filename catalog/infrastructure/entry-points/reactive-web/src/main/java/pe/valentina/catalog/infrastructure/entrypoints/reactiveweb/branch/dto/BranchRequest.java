package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.branch.dto;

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
public class BranchRequest {

    @NotBlank(message = "must not be blank")
    @Size(max = 20, message = "must have at most 20 characters")
    private String code;

    @NotBlank(message = "must not be blank")
    @Size(max = 100, message = "must have at most 100 characters")
    private String name;

    /** Optional (ADR 0021); on update, leaving it out removes the address. */
    @Size(max = 250, message = "must have at most 250 characters")
    private String address;
}
