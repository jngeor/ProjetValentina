package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.response;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebInputException;
import pe.valentina.inventory.catalog.domain.model.exceptions.ConflictException;
import pe.valentina.inventory.catalog.domain.model.exceptions.DuplicateException;
import pe.valentina.inventory.catalog.domain.model.exceptions.NotFoundException;
import reactor.core.publisher.Mono;

/**
 * Translates any error raised while handling a request into the standard {@link ApiResponse}.
 * Domain exceptions are mapped by their base class (ADR 0012); unexpected errors are logged here, once (ADR 0009).
 */
@Slf4j
@Component
public class ErrorHandler {

    public Mono<ServerResponse> handle(Throwable error, ServerRequest request) {
        return switch (error) {
            case ServerWebInputException e ->
                    Responses.error(HttpStatus.BAD_REQUEST, ResponseType.VALIDATION_ERROR, e.getReason());
            case NotFoundException e ->
                    Responses.error(HttpStatus.NOT_FOUND, ResponseType.NOT_FOUND, e.getMessage());
            case DuplicateException e ->
                    Responses.error(HttpStatus.CONFLICT, ResponseType.CONFLICT, e.getMessage());
            case ConflictException e ->
                    Responses.error(HttpStatus.CONFLICT, ResponseType.CONFLICT, e.getMessage());
            default -> {
                log.error("Unexpected error on {} {}", request.method(), request.path(), error);
                yield Responses.error(HttpStatus.INTERNAL_SERVER_ERROR, ResponseType.INTERNAL_ERROR,
                        "Unexpected error");
            }
        };
    }
}
