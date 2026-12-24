package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand;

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
import pe.valentina.catalog.domain.model.brand.Brand;
import pe.valentina.catalog.domain.usecase.brand.BrandUseCase;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand.dto.BrandRequest;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand.dto.BrandResponse;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ResponseType;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.Responses;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class BrandHandler {

    private static final String NOT_FOUND = "Brand not found";

    private final BrandUseCase useCase;
    private final Validator validator;

    public Mono<ServerResponse> create(ServerRequest request) {
        return withValidBody(request, body -> useCase.create(body.getName())
                .flatMap(created -> Responses.success(HttpStatus.CREATED, toResponse(created))));
    }

    public Mono<ServerResponse> findAll(ServerRequest request) {
        return useCase.findAll()
                .map(BrandHandler::toResponse)
                .collectList()
                .flatMap(brands -> Responses.success(HttpStatus.OK, brands));
    }

    public Mono<ServerResponse> findById(ServerRequest request) {
        return idOf(request)
                .flatMap(useCase::findById)
                .flatMap(found -> Responses.success(HttpStatus.OK, toResponse(found)))
                .switchIfEmpty(notFound());
    }

    public Mono<ServerResponse> update(ServerRequest request) {
        return idOf(request)
                .flatMap(id -> withValidBody(request, body -> useCase
                        .update(new Brand(id, body.getName(), null, null))
                        .flatMap(updated -> Responses.success(HttpStatus.OK, toResponse(updated)))));
    }

    public Mono<ServerResponse> delete(ServerRequest request) {
        return idOf(request)
                .flatMap(useCase::delete)
                .then(Responses.success(HttpStatus.OK, null));
    }

    private Mono<ServerResponse> withValidBody(ServerRequest request,
                                               Function<BrandRequest, Mono<ServerResponse>> action) {
        return request.bodyToMono(BrandRequest.class)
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

    private static BrandResponse toResponse(Brand brand) {
        return BrandResponse.builder()
                .id(brand.id())
                .name(brand.name())
                .createdAt(brand.createdAt())
                .updatedAt(brand.updatedAt())
                .build();
    }
}
