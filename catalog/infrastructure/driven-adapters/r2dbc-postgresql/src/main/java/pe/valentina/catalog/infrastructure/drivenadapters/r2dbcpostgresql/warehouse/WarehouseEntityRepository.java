package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.warehouse;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface WarehouseEntityRepository extends ReactiveCrudRepository<WarehouseEntity, UUID> {

    Mono<WarehouseEntity> findByIdAndActiveTrue(UUID id);

    @Query("SELECT * FROM warehouse WHERE active = TRUE AND lower(code) = lower(:code)")
    Mono<WarehouseEntity> findActiveByCodeIgnoreCase(String code);

    Flux<WarehouseEntity> findAllByActiveTrue();

    Flux<WarehouseEntity> findAllByBranchIdAndActiveTrue(UUID branchId);

    Mono<Boolean> existsByBranchIdAndActiveTrue(UUID branchId);

    @Modifying
    @Query("UPDATE warehouse SET active = FALSE, updated_at = :updatedAt WHERE id = :id AND active = TRUE")
    Mono<Integer> deactivate(UUID id, Instant updatedAt);
}
