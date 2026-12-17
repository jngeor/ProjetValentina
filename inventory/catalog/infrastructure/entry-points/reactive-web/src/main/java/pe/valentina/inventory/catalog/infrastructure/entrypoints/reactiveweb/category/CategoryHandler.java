package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.category;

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
import pe.valentina.inventory.catalog.domain.model.category.Category;
import pe.valentina.inventory.catalog.domain.usecase.category.CategoryUseCase;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.category.dto.CategoryRequest;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.category.dto.CategoryResponse;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.response.ResponseType;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.response.Responses;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class CategoryHandler {

    private static final String NOT_FOUND = "Category not found";

    private final CategoryUseCase useCase;
    private final Validator validator;

    public Mono<ServerResponse> create(ServerRequest request) {
        return withValidBody(request, body -> useCase
                .create(body.getName(), body.getDescription(), body.getParentCategoryId())
                .flatMap(created -> Responses.success(HttpStatus.CREATED, toResponse(created))));
    }

    public Mono<ServerResponse> findAll(ServerRequest request) {
        return useCase.findAll()
                .map(CategoryHandler::toResponse)
                .collectList()
                .flatMap(categories -> Responses.success(HttpStatus.OK, categories));
    }

    public Mono<ServerResponse> findById(ServerRequest request) {
        return idOf(request)
                .flatMap(useCase::findById)
                .flatMap(found -> Responses.success(HttpStatus.OK, toResponse(found)))
                .switchIfEmpty(notFound());
    }

    public Mono<ServerResponse> findChildren(ServerRequest request) {
        return idOf(request)
                .flatMap(id -> useCase.findChildren(id)
                        .map(CategoryHandler::toResponse)
                        .collectList())
                .flatMap(children -> Responses.success(HttpStatus.OK, children));
    }

    public Mono<ServerResponse> update(ServerRequest request) {
        return idOf(request)
                .flatMap(id -> withValidBody(request, body -> useCase
                        .update(new Category(id, body.getName(), body.getDescription(), body.getParentCategoryId(),
                                null, null))
                        .flatMap(updated -> Responses.success(HttpStatus.OK, toResponse(updated)))));
    }

    public Mono<ServerResponse> delete(ServerRequest request) {
        return idOf(request)
                .flatMap(useCase::delete)
                .then(Responses.success(HttpStatus.OK, null));
    }

    private Mono<ServerResponse> withValidBody(ServerRequest request,
                                               Function<CategoryRequest, Mono<ServerResponse>> action) {
        return request.bodyToMono(CategoryRequest.class)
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

    private static CategoryResponse toResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.id())
                .name(category.name())
                .description(category.description())
                .parentCategoryId(category.parentCategoryId())
                .createdAt(category.createdAt())
                .updatedAt(category.updatedAt())
                .build();
    }
}
