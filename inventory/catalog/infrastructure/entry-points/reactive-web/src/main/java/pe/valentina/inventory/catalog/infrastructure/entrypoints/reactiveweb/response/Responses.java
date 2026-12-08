package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.response;

import lombok.experimental.UtilityClass;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * Builds {@link ServerResponse}s whose body is always an {@link ApiResponse}.
 */
@UtilityClass
public class Responses {

    public Mono<ServerResponse> success(HttpStatus status, Object data) {
        return build(status, ResponseType.SUCCESS, data);
    }

    public Mono<ServerResponse> error(HttpStatus status, ResponseType type, Object explanation) {
        return build(status, type, explanation);
    }

    private Mono<ServerResponse> build(HttpStatus status, ResponseType type, Object data) {
        return ServerResponse.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(ApiResponse.builder()
                        .code(status.value())
                        .type(type)
                        .data(data)
                        .build());
    }
}
