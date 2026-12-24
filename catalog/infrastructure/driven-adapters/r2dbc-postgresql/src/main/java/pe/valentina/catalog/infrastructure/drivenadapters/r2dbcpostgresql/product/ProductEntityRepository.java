package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.product;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface ProductEntityRepository extends ReactiveCrudRepository<ProductEntity, UUID> {

    /** Active products with the name of their brand (ADR 0020); each read query adds its own condition. */
    String SELECT_ROWS = "SELECT p.*, b.name AS brand_name FROM product p LEFT JOIN brand b ON b.id = p.brand_id "
            + "WHERE p.active = TRUE ";

    Mono<ProductEntity> findByIdAndActiveTrue(UUID id);

    @Query(SELECT_ROWS + "AND p.id = :id")
    Mono<ProductRow> findRowById(UUID id);

    @Query(SELECT_ROWS + "AND lower(p.sku) = lower(:sku)")
    Mono<ProductRow> findRowBySkuIgnoreCase(String sku);

    @Query(SELECT_ROWS)
    Flux<ProductRow> findAllRows();

    @Query(SELECT_ROWS + "AND p.category_id = :categoryId")
    Flux<ProductRow> findRowsByCategoryId(UUID categoryId);

    @Query(SELECT_ROWS + "AND p.brand_id = :brandId")
    Flux<ProductRow> findRowsByBrandId(UUID brandId);

    Mono<Boolean> existsByCategoryIdAndActiveTrue(UUID categoryId);

    Mono<Boolean> existsByBaseUnitOfMeasureIdAndActiveTrue(UUID baseUnitOfMeasureId);

    Mono<Boolean> existsByBrandIdAndActiveTrue(UUID brandId);

    @Modifying
    @Query("UPDATE product SET active = FALSE, updated_at = :updatedAt WHERE id = :id AND active = TRUE")
    Mono<Integer> deactivate(UUID id, Instant updatedAt);
}
