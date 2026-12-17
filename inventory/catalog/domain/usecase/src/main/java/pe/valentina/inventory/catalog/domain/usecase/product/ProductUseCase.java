package pe.valentina.inventory.catalog.domain.usecase.product;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.inventory.catalog.domain.model.category.gateways.CategoryRepository;
import pe.valentina.inventory.catalog.domain.model.product.Product;
import pe.valentina.inventory.catalog.domain.model.product.ProductType;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.ProductBaseUnitChangeNotAllowedException;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.ProductNotFoundException;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.ProductSkuChangeNotAllowedException;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.ProductTypeChangeNotAllowedException;
import pe.valentina.inventory.catalog.domain.model.product.gateways.ProductRepository;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureNotFoundException;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Product operations plus the rules of ADR 0017: the category and the base unit of measure must exist,
 * and sku, base unit of measure and type cannot change after creation.
 * The use case stamps createdAt/updatedAt with the server clock (ADR 0018).
 */
@RequiredArgsConstructor
public class ProductUseCase {

    private final ProductRepository repository;
    private final CategoryRepository categoryRepository;
    private final UnitOfMeasureRepository unitOfMeasureRepository;
    private final Clock clock;

    public Mono<Product> create(String sku, String name, String description, UUID categoryId,
                                UUID baseUnitOfMeasureId, ProductType type) {
        return requireCategory(categoryId)
                .then(requireUnitOfMeasure(baseUnitOfMeasureId))
                .then(Mono.defer(() -> repository.create(sku, name, description, categoryId, baseUnitOfMeasureId,
                        type, clock.instant())));
    }

    public Mono<Product> findById(UUID id) {
        return repository.findById(id);
    }

    public Mono<Product> findBySku(String sku) {
        return repository.findBySku(sku);
    }

    public Flux<Product> findAll() {
        return repository.findAll();
    }

    public Flux<Product> findByCategoryId(UUID categoryId) {
        return requireCategory(categoryId)
                .thenMany(Flux.defer(() -> repository.findByCategoryId(categoryId)));
    }

    public Mono<Product> update(Product product) {
        return repository.findById(product.id())
                .switchIfEmpty(Mono.error(() -> new ProductNotFoundException(product.id())))
                .flatMap(current -> {
                    if (!Objects.equals(current.sku(), product.sku())) {
                        return Mono.error(new ProductSkuChangeNotAllowedException(product.id()));
                    }
                    if (!Objects.equals(current.baseUnitOfMeasureId(), product.baseUnitOfMeasureId())) {
                        return Mono.error(new ProductBaseUnitChangeNotAllowedException(product.id()));
                    }
                    if (current.type() != product.type()) {
                        return Mono.error(new ProductTypeChangeNotAllowedException(product.id()));
                    }
                    return requireCategory(product.categoryId())
                            .then(Mono.defer(() -> repository.update(new Product(product.id(), product.sku(),
                                    product.name(), product.description(), product.categoryId(),
                                    product.baseUnitOfMeasureId(), product.type(), product.createdAt(),
                                    clock.instant()))));
                });
    }

    public Mono<Void> delete(UUID id) {
        return repository.delete(id, clock.instant());
    }

    private Mono<Void> requireCategory(UUID categoryId) {
        return categoryRepository.findById(categoryId)
                .switchIfEmpty(Mono.error(() -> new CategoryNotFoundException(categoryId)))
                .then();
    }

    private Mono<Void> requireUnitOfMeasure(UUID unitOfMeasureId) {
        return unitOfMeasureRepository.findById(unitOfMeasureId)
                .switchIfEmpty(Mono.error(() -> new UnitOfMeasureNotFoundException(unitOfMeasureId)))
                .then();
    }
}
