package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Standard response for every endpoint.
 * <ul>
 *     <li>Success: {@code code} = HTTP status, {@code type} = SUCCESS, {@code data} = output object.</li>
 *     <li>Error: {@code code} = HTTP status, {@code type} = error type, {@code data} = error explanation.</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {

    private int code;
    private ResponseType type;
    private T data;
}
