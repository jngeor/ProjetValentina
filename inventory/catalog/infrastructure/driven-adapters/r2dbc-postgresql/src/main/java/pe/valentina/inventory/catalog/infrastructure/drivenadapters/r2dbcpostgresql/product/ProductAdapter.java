package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.product;

import java.time.Instant;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.inventory.catalog.domain.model.product.Product;
import pe.valentina.inventory.catalog.domain.model.product.ProductType;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.DuplicateProductSkuException;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.ProductNotFoundException;
import pe.valentina.inventory.catalog.domain.model.product.gateways.ProductRepository;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureNotFoundException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Repository
public class ProductAdapter implements ProductRepository {

    /** Constraint names in V3__create_product.sql; any other violation is the unique sku index. */
    private static final String CATEGORY_FOREIGN_KEY = "product_category_id_fk";
    private static final String BASE_UNIT_FOREIGN_KEY = "product_base_unit_of_measure_id_fk";

    private final ProductEntityRepository repository;
    private final R2dbcEntityTemplate template;

    ProductAdapter(ProductEntityRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Mono<Product> create(String sku, String name, String description, UUID categoryId,
                                UUID baseUnitOfMeasureId, ProductType type, Instant createdAt) {
        return template.insert(new ProductEntity(UUID.randomUUID(), sku, name, description, categoryId,
                        baseUnitOfMeasureId, type, true, createdAt, createdAt))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> translate(error, sku, categoryId, baseUnitOfMeasureId))
                .map(ProductAdapter::toDomain)
                .doOnNext(created -> log.info("Product created: id={}, sku={}", created.id(), created.sku()));
    }

    @Override
    public Mono<Product> findById(UUID id) {
        return repository.findByIdAndActiveTrue(id)
                .map(ProductAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding product by id={}", id));
    }

    @Override
    public Mono<Product> findBySku(String sku) {
        return repository.findActiveBySkuIgnoreCase(sku)
                .map(ProductAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding product by sku={}", sku));
    }

    @Override
    public Flux<Product> findAll() {
        return repository.findAllByActiveTrue()
                .map(ProductAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding all products"));
    }

    @Override
    public Flux<Product> findByCategoryId(UUID categoryId) {
        return repository.findAllByCategoryIdAndActiveTrue(categoryId)
                .map(ProductAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding products of category id={}", categoryId));
    }

    @Override
    public Mono<Boolean> existsByCategoryId(UUID categoryId) {
        return repository.existsByCategoryIdAndActiveTrue(categoryId)
                .doOnSubscribe(subscription -> log.debug("Checking products of category id={}", categoryId));
    }

    @Override
    public Mono<Boolean> existsByBaseUnitOfMeasureId(UUID baseUnitOfMeasureId) {
        return repository.existsByBaseUnitOfMeasureIdAndActiveTrue(baseUnitOfMeasureId)
                .doOnSubscribe(subscription ->
                        log.debug("Checking products of unit of measure id={}", baseUnitOfMeasureId));
    }

    @Override
    public Mono<Product> update(Product product) {
        return repository.findByIdAndActiveTrue(product.id())
                .flatMap(current -> repository.save(new ProductEntity(current.id(), product.sku(), product.name(),
                        product.description(), product.categoryId(), product.baseUnitOfMeasureId(), product.type(),
                        true, current.createdAt(), product.updatedAt())))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> translate(error, product.sku(), product.categoryId(), product.baseUnitOfMeasureId()))
                .map(ProductAdapter::toDomain)
                .doOnNext(updated -> log.info("Product updated: id={}, sku={}", updated.id(), updated.sku()))
                .switchIfEmpty(Mono.defer(() -> {
                    log.warn("Product not found for update: id={}", product.id());
                    return Mono.error(new ProductNotFoundException(product.id()));
                }));
    }

    @Override
    public Mono<Void> delete(UUID id, Instant deletedAt) {
        return repository.deactivate(id, deletedAt)
                .flatMap(deactivated -> {
                    if (deactivated > 0) {
                        log.info("Product deleted: id={}", id);
                        return Mono.<Void>empty();
                    }
                    log.warn("Product not found for delete: id={}", id);
                    return Mono.<Void>error(new ProductNotFoundException(id));
                });
    }

    private static RuntimeException translate(DataIntegrityViolationException error, String sku, UUID categoryId,
                                              UUID baseUnitOfMeasureId) {
        String message = String.valueOf(error.getMessage());
        if (message.contains(CATEGORY_FOREIGN_KEY)) {
            return new CategoryNotFoundException(categoryId);
        }
        if (message.contains(BASE_UNIT_FOREIGN_KEY)) {
            return new UnitOfMeasureNotFoundException(baseUnitOfMeasureId);
        }
        return new DuplicateProductSkuException(sku);
    }

    private static Product toDomain(ProductEntity entity) {
        return new Product(entity.id(), entity.sku(), entity.name(), entity.description(), entity.categoryId(),
                entity.baseUnitOfMeasureId(), entity.type(), entity.createdAt(), entity.updatedAt());
    }
}
