package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.brand;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface BrandEntityRepository extends ReactiveCrudRepository<BrandEntity, UUID> {

    Mono<BrandEntity> findByIdAndActiveTrue(UUID id);

    Flux<BrandEntity> findAllByActiveTrue();

    @Modifying
    @Query("UPDATE brand SET active = FALSE, updated_at = :updatedAt WHERE id = :id AND active = TRUE")
    Mono<Integer> deactivate(UUID id, Instant updatedAt);
}
