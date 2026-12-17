package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebInputException;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import pe.valentina.inventory.catalog.domain.usecase.unitofmeasure.UnitOfMeasureUseCase;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.response.ResponseType;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.response.Responses;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.dto.UnitOfMeasureRequest;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.dto.UnitOfMeasureResponse;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class UnitOfMeasureHandler {

    private static final String NOT_FOUND = "Unit of measure not found";

    private final UnitOfMeasureUseCase useCase;
    private final Validator validator;

    public Mono<ServerResponse> create(ServerRequest request) {
        return withValidBody(request, body -> useCase.create(body.getCode(), body.getName())
                .flatMap(created -> Responses.success(HttpStatus.CREATED, toResponse(created))));
    }

    public Mono<ServerResponse> findAll(ServerRequest request) {
        return useCase.findAll()
                .map(UnitOfMeasureHandler::toResponse)
                .collectList()
                .flatMap(units -> Responses.success(HttpStatus.OK, units));
    }

    public Mono<ServerResponse> findById(ServerRequest request) {
        return idOf(request)
                .flatMap(useCase::findById)
                .flatMap(found -> Responses.success(HttpStatus.OK, toResponse(found)))
                .switchIfEmpty(notFound());
    }

    public Mono<ServerResponse> findByCode(ServerRequest request) {
        return useCase.findByCode(request.pathVariable("code"))
                .flatMap(found -> Responses.success(HttpStatus.OK, toResponse(found)))
                .switchIfEmpty(notFound());
    }

    public Mono<ServerResponse> update(ServerRequest request) {
        return idOf(request)
                .flatMap(id -> withValidBody(request, body -> useCase
                        .update(new UnitOfMeasure(id, body.getCode(), body.getName(), null, null))
                        .flatMap(updated -> Responses.success(HttpStatus.OK, toResponse(updated)))));
    }

    public Mono<ServerResponse> delete(ServerRequest request) {
        return idOf(request)
                .flatMap(useCase::delete)
                .then(Responses.success(HttpStatus.OK, null));
    }

    private Mono<ServerResponse> withValidBody(ServerRequest request,
                                               Function<UnitOfMeasureRequest, Mono<ServerResponse>> action) {
        return request.bodyToMono(UnitOfMeasureRequest.class)
                .switchIfEmpty(Mono.error(new ServerWebInputException("Request body is required")))
                .flatMap(body -> {
                    List<String> errors = validator.validate(body).stream()
                            .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                            .sorted()
                            .toList();
                    return errors.isEmpty()
                            ? action.apply(body)
                            : Responses.error(HttpStatus.BAD_REQUEST, ResponseType.VALIDATION_ERROR, errors);
                });
    }

    private static Mono<UUID> idOf(ServerRequest request) {
        return Mono.fromCallable(() -> UUID.fromString(request.pathVariable("id")))
                .onErrorMap(IllegalArgumentException.class,
                        error -> new ServerWebInputException("Invalid id: " + request.pathVariable("id")));
    }

    private static Mono<ServerResponse> notFound() {
        return Mono.defer(() -> Responses.error(HttpStatus.NOT_FOUND, ResponseType.NOT_FOUND, NOT_FOUND));
    }

    private static UnitOfMeasureResponse toResponse(UnitOfMeasure unitOfMeasure) {
        return UnitOfMeasureResponse.builder()
                .id(unitOfMeasure.id())
                .code(unitOfMeasure.code())
                .name(unitOfMeasure.name())
                .createdAt(unitOfMeasure.createdAt())
                .updatedAt(unitOfMeasure.updatedAt())
                .build();
    }
}
