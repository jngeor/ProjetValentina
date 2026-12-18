package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.category;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface CategoryEntityRepository extends ReactiveCrudRepository<CategoryEntity, UUID> {

    Mono<CategoryEntity> findByIdAndActiveTrue(UUID id);

    Flux<CategoryEntity> findAllByActiveTrue();

    Flux<CategoryEntity> findAllByParentCategoryIdAndActiveTrue(UUID parentCategoryId);

    @Modifying
    @Query("UPDATE category SET active = FALSE, updated_at = :updatedAt WHERE id = :id AND active = TRUE")
    Mono<Integer> deactivate(UUID id, Instant updatedAt);
}
