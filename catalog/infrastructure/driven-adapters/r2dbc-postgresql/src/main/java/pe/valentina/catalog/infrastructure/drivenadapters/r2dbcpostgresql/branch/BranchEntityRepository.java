package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.branch;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface BranchEntityRepository extends ReactiveCrudRepository<BranchEntity, UUID> {

    Mono<BranchEntity> findByIdAndActiveTrue(UUID id);

    @Query("SELECT * FROM branch WHERE active = TRUE AND lower(code) = lower(:code)")
    Mono<BranchEntity> findActiveByCodeIgnoreCase(String code);

    Flux<BranchEntity> findAllByActiveTrue();

    @Modifying
    @Query("UPDATE branch SET active = FALSE, updated_at = :updatedAt WHERE id = :id AND active = TRUE")
    Mono<Integer> deactivate(UUID id, Instant updatedAt);
}
