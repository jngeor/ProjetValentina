package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product;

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
import pe.valentina.catalog.domain.model.product.Product;
import pe.valentina.catalog.domain.usecase.product.ProductUseCase;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.dto.ProductRequest;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.dto.ProductResponse;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ResponseType;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.Responses;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class ProductHandler {

    private static final String NOT_FOUND = "Product not found";

    private final ProductUseCase useCase;
    private final Validator validator;

    public Mono<ServerResponse> create(ServerRequest request) {
        return withValidBody(request, body -> useCase
                .create(body.getSku(), body.getName(), body.getDescription(), body.getCategoryId(),
                        body.getBaseUnitOfMeasureId(), body.getBrandId(), body.getType())
                .flatMap(created -> Responses.success(HttpStatus.CREATED, toResponse(created))));
    }

    public Mono<ServerResponse> findAll(ServerRequest request) {
        return useCase.findAll()
                .map(ProductHandler::toResponse)
                .collectList()
                .flatMap(products -> Responses.success(HttpStatus.OK, products));
    }

    public Mono<ServerResponse> findById(ServerRequest request) {
        return idOf(request)
                .flatMap(useCase::findById)
                .flatMap(found -> Responses.success(HttpStatus.OK, toResponse(found)))
                .switchIfEmpty(notFound());
    }

    public Mono<ServerResponse> findBySku(ServerRequest request) {
        return useCase.findBySku(request.pathVariable("sku"))
                .flatMap(found -> Responses.success(HttpStatus.OK, toResponse(found)))
                .switchIfEmpty(notFound());
    }

    /** Serves {@code /categories/{id}/products}: the {@code id} path variable is the category. */
    public Mono<ServerResponse> findByCategory(ServerRequest request) {
        return idOf(request)
                .flatMap(categoryId -> useCase.findByCategoryId(categoryId)
                        .map(ProductHandler::toResponse)
                        .collectList())
                .flatMap(products -> Responses.success(HttpStatus.OK, products));
    }

    /** Serves {@code /brands/{id}/products}: the {@code id} path variable is the brand. */
    public Mono<ServerResponse> findByBrand(ServerRequest request) {
        return idOf(request)
                .flatMap(brandId -> useCase.findByBrandId(brandId)
                        .map(ProductHandler::toResponse)
                        .collectList())
                .flatMap(products -> Responses.success(HttpStatus.OK, products));
    }

    public Mono<ServerResponse> update(ServerRequest request) {
        return idOf(request)
                .flatMap(id -> withValidBody(request, body -> useCase
                        .update(new Product(id, body.getSku(), body.getName(), body.getDescription(),
                                body.getCategoryId(), body.getBaseUnitOfMeasureId(), body.getBrandId(), null,
                                body.getType(), null, null))
                        .flatMap(updated -> Responses.success(HttpStatus.OK, toResponse(updated)))));
    }

    public Mono<ServerResponse> delete(ServerRequest request) {
        return idOf(request)
                .flatMap(useCase::delete)
                .then(Responses.success(HttpStatus.OK, null));
    }

    private Mono<ServerResponse> withValidBody(ServerRequest request,
                                               Function<ProductRequest, Mono<ServerResponse>> action) {
        return request.bodyToMono(ProductRequest.class)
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

    /** Name followed by the brand, or the name alone when the product has no brand (ADR 0020). */
    private static String displayName(Product product) {
        return product.brandName() == null ? product.name() : product.name() + " " + product.brandName();
    }

    private static ProductResponse toResponse(Product product) {
        return ProductResponse.builder()
                .id(product.id())
                .sku(product.sku())
                .name(product.name())
                .displayName(displayName(product))
                .description(product.description())
                .categoryId(product.categoryId())
                .baseUnitOfMeasureId(product.baseUnitOfMeasureId())
                .brandId(product.brandId())
                .type(product.type())
                .createdAt(product.createdAt())
                .updatedAt(product.updatedAt())
                .build();
    }
}
