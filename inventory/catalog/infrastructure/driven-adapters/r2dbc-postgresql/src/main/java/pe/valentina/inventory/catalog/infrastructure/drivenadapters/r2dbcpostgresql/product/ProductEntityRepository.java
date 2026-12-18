package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.product;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface ProductEntityRepository extends ReactiveCrudRepository<ProductEntity, UUID> {

    Mono<ProductEntity> findByIdAndActiveTrue(UUID id);

    @Query("SELECT * FROM product WHERE lower(sku) = lower(:sku) AND active = TRUE")
    Mono<ProductEntity> findActiveBySkuIgnoreCase(String sku);

    Flux<ProductEntity> findAllByActiveTrue();

    Flux<ProductEntity> findAllByCategoryIdAndActiveTrue(UUID categoryId);

    Mono<Boolean> existsByCategoryIdAndActiveTrue(UUID categoryId);

    Mono<Boolean> existsByBaseUnitOfMeasureIdAndActiveTrue(UUID baseUnitOfMeasureId);

    @Modifying
    @Query("UPDATE product SET active = FALSE, updated_at = :updatedAt WHERE id = :id AND active = TRUE")
    Mono<Integer> deactivate(UUID id, Instant updatedAt);
}
