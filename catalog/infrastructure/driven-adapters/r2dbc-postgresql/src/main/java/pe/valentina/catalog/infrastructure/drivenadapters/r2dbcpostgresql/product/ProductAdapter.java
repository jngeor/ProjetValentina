package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.product;

import java.time.Instant;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import pe.valentina.catalog.domain.model.brand.exceptions.BrandNotFoundException;
import pe.valentina.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.catalog.domain.model.product.Product;
import pe.valentina.catalog.domain.model.product.ProductType;
import pe.valentina.catalog.domain.model.product.exceptions.DuplicateProductNameException;
import pe.valentina.catalog.domain.model.product.exceptions.DuplicateProductSkuException;
import pe.valentina.catalog.domain.model.product.exceptions.ProductNotFoundException;
import pe.valentina.catalog.domain.model.product.gateways.ProductRepository;
import pe.valentina.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureNotFoundException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Repository
public class ProductAdapter implements ProductRepository {

    /**
     * Constraint names in V3__create_product.sql and V6__add_brand_to_product.sql; any other violation is the
     * unique sku index.
     */
    private static final String CATEGORY_FOREIGN_KEY = "product_category_id_fk";
    private static final String BASE_UNIT_FOREIGN_KEY = "product_base_unit_of_measure_id_fk";
    private static final String BRAND_FOREIGN_KEY = "product_brand_id_fk";
    private static final String NAME_BRAND_UNIQUE_INDEX = "product_name_brand_active_uk";

    private final ProductEntityRepository repository;
    private final R2dbcEntityTemplate template;

    ProductAdapter(ProductEntityRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Mono<Product> create(String sku, String name, String description, UUID categoryId,
                                UUID baseUnitOfMeasureId, UUID brandId, ProductType type, Instant createdAt) {
        return template.insert(new ProductEntity(UUID.randomUUID(), sku, name, description, categoryId,
                        baseUnitOfMeasureId, brandId, type, true, createdAt, createdAt))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> translate(error, sku, name, categoryId, baseUnitOfMeasureId, brandId))
                .flatMap(inserted -> repository.findRowById(inserted.id()))
                .map(ProductAdapter::toDomain)
                .doOnNext(created -> log.info("Product created: id={}, sku={}", created.id(), created.sku()));
    }

    @Override
    public Mono<Product> findById(UUID id) {
        return repository.findRowById(id)
                .map(ProductAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding product by id={}", id));
    }

    @Override
    public Mono<Product> findBySku(String sku) {
        return repository.findRowBySkuIgnoreCase(sku)
                .map(ProductAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding product by sku={}", sku));
    }

    @Override
    public Flux<Product> findAll() {
        return repository.findAllRows()
                .map(ProductAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding all products"));
    }

    @Override
    public Flux<Product> findByCategoryId(UUID categoryId) {
        return repository.findRowsByCategoryId(categoryId)
                .map(ProductAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding products of category id={}", categoryId));
    }

    @Override
    public Flux<Product> findByBrandId(UUID brandId) {
        return repository.findRowsByBrandId(brandId)
                .map(ProductAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding products of brand id={}", brandId));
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
    public Mono<Boolean> existsByBrandId(UUID brandId) {
        return repository.existsByBrandIdAndActiveTrue(brandId)
                .doOnSubscribe(subscription -> log.debug("Checking products of brand id={}", brandId));
    }

    @Override
    public Mono<Product> update(Product product) {
        return repository.findByIdAndActiveTrue(product.id())
                .flatMap(current -> repository.save(new ProductEntity(current.id(), product.sku(), product.name(),
                        product.description(), product.categoryId(), product.baseUnitOfMeasureId(),
                        product.brandId(), product.type(), true, current.createdAt(), product.updatedAt())))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> translate(error, product.sku(), product.name(), product.categoryId(),
                                product.baseUnitOfMeasureId(), product.brandId()))
                .flatMap(saved -> repository.findRowById(saved.id()))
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

    private static RuntimeException translate(DataIntegrityViolationException error, String sku, String name,
                                              UUID categoryId, UUID baseUnitOfMeasureId, UUID brandId) {
        String message = String.valueOf(error.getMessage());
        if (message.contains(CATEGORY_FOREIGN_KEY)) {
            return new CategoryNotFoundException(categoryId);
        }
        if (message.contains(BASE_UNIT_FOREIGN_KEY)) {
            return new UnitOfMeasureNotFoundException(baseUnitOfMeasureId);
        }
        if (message.contains(BRAND_FOREIGN_KEY)) {
            return new BrandNotFoundException(brandId);
        }
        if (message.contains(NAME_BRAND_UNIQUE_INDEX)) {
            return new DuplicateProductNameException(name);
        }
        return new DuplicateProductSkuException(sku);
    }

    private static Product toDomain(ProductRow row) {
        return new Product(row.id(), row.sku(), row.name(), row.description(), row.categoryId(),
                row.baseUnitOfMeasureId(), row.brandId(), row.brandName(), row.type(), row.createdAt(),
                row.updatedAt());
    }
}
