package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse;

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
import pe.valentina.catalog.domain.model.warehouse.Warehouse;
import pe.valentina.catalog.domain.usecase.warehouse.WarehouseUseCase;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse.dto.WarehouseRequest;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse.dto.WarehouseResponse;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ResponseType;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.Responses;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class WarehouseHandler {

    private static final String NOT_FOUND = "Warehouse not found";

    private final WarehouseUseCase useCase;
    private final Validator validator;

    public Mono<ServerResponse> create(ServerRequest request) {
        return withValidBody(request, body -> useCase
                .create(body.getBranchId(), body.getCode(), body.getName(), body.getAddress())
                .flatMap(created -> Responses.success(HttpStatus.CREATED, toResponse(created))));
    }

    public Mono<ServerResponse> findAll(ServerRequest request) {
        return useCase.findAll()
                .map(WarehouseHandler::toResponse)
                .collectList()
                .flatMap(warehouses -> Responses.success(HttpStatus.OK, warehouses));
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

    /** Serves {@code /branches/{id}/warehouses}: the {@code id} path variable is the branch. */
    public Mono<ServerResponse> findByBranch(ServerRequest request) {
        return idOf(request)
                .flatMap(branchId -> useCase.findByBranchId(branchId)
                        .map(WarehouseHandler::toResponse)
                        .collectList())
                .flatMap(warehouses -> Responses.success(HttpStatus.OK, warehouses));
    }

    public Mono<ServerResponse> update(ServerRequest request) {
        return idOf(request)
                .flatMap(id -> withValidBody(request, body -> useCase
                        .update(new Warehouse(id, body.getBranchId(), body.getCode(), body.getName(), body.getAddress(),
                                null, null))
                        .flatMap(updated -> Responses.success(HttpStatus.OK, toResponse(updated)))));
    }

    public Mono<ServerResponse> delete(ServerRequest request) {
        return idOf(request)
                .flatMap(useCase::delete)
                .then(Responses.success(HttpStatus.OK, null));
    }

    private Mono<ServerResponse> withValidBody(ServerRequest request,
                                               Function<WarehouseRequest, Mono<ServerResponse>> action) {
        return request.bodyToMono(WarehouseRequest.class)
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

    private static WarehouseResponse toResponse(Warehouse warehouse) {
        return WarehouseResponse.builder()
                .id(warehouse.id())
                .branchId(warehouse.branchId())
                .code(warehouse.code())
                .name(warehouse.name())
                .address(warehouse.address())
                .createdAt(warehouse.createdAt())
                .updatedAt(warehouse.updatedAt())
                .build();
    }
}
