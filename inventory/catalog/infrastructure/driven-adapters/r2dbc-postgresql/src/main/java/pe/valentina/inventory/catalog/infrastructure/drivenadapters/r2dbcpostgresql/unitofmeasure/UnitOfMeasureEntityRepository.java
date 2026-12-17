package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.unitofmeasure;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface UnitOfMeasureEntityRepository extends ReactiveCrudRepository<UnitOfMeasureEntity, UUID> {

    Mono<UnitOfMeasureEntity> findByIdAndActiveTrue(UUID id);

    Mono<UnitOfMeasureEntity> findByCodeAndActiveTrue(String code);

    Flux<UnitOfMeasureEntity> findAllByActiveTrue();

    @Modifying
    @Query("UPDATE unit_of_measure SET active = FALSE, updated_at = :updatedAt WHERE id = :id AND active = TRUE")
    Mono<Integer> deactivate(UUID id, Instant updatedAt);
}
