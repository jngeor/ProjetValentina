package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.warehouse;

import java.time.Instant;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.warehouse.Warehouse;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseNotFoundException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.DuplicateWarehouseCodeException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.DuplicateWarehouseNameException;
import pe.valentina.catalog.domain.model.warehouse.gateways.WarehouseRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Repository
public class WarehouseAdapter implements WarehouseRepository {

    private static final String BRANCH_FOREIGN_KEY = "warehouse_branch_id_fk";
    private static final String NAME_UNIQUE_INDEX = "warehouse_branch_name_active_uk";

    private final WarehouseEntityRepository repository;
    private final R2dbcEntityTemplate template;

    WarehouseAdapter(WarehouseEntityRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Mono<Warehouse> create(UUID branchId, String code, String name, String address, Instant createdAt) {
        return template.insert(new WarehouseEntity(UUID.randomUUID(), branchId, code, name, address, true,
                        createdAt, createdAt))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> translate(error, branchId, code, name))
                .map(WarehouseAdapter::toDomain)
                .doOnNext(created -> log.info("Warehouse created: id={}, code={}", created.id(), created.code()));
    }

    @Override
    public Mono<Warehouse> findById(UUID id) {
        return repository.findByIdAndActiveTrue(id)
                .map(WarehouseAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding warehouse by id={}", id));
    }

    @Override
    public Mono<Warehouse> findByCode(String code) {
        return repository.findActiveByCodeIgnoreCase(code)
                .map(WarehouseAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding warehouse by code={}", code));
    }

    @Override
    public Flux<Warehouse> findAll() {
        return repository.findAllByActiveTrue()
                .map(WarehouseAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding all warehouses"));
    }

    @Override
    public Flux<Warehouse> findByBranchId(UUID branchId) {
        return repository.findAllByBranchIdAndActiveTrue(branchId)
                .map(WarehouseAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding warehouses of branch id={}", branchId));
    }

    @Override
    public Mono<Boolean> existsByBranchId(UUID branchId) {
        return repository.existsByBranchIdAndActiveTrue(branchId)
                .doOnSubscribe(subscription -> log.debug("Checking warehouses of branch id={}", branchId));
    }

    @Override
    public Mono<Warehouse> update(Warehouse warehouse) {
        return repository.findByIdAndActiveTrue(warehouse.id())
                .flatMap(current -> repository.save(new WarehouseEntity(current.id(), warehouse.branchId(),
                        warehouse.code(), warehouse.name(), warehouse.address(), true, current.createdAt(),
                        warehouse.updatedAt())))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> translate(error, warehouse.branchId(), warehouse.code(), warehouse.name()))
                .map(WarehouseAdapter::toDomain)
                .doOnNext(updated -> log.info("Warehouse updated: id={}, code={}", updated.id(), updated.code()))
                .switchIfEmpty(Mono.defer(() -> {
                    log.warn("Warehouse not found for update: id={}", warehouse.id());
                    return Mono.error(new WarehouseNotFoundException(warehouse.id()));
                }));
    }

    @Override
    public Mono<Void> delete(UUID id, Instant deletedAt) {
        return repository.deactivate(id, deletedAt)
                .flatMap(deactivated -> {
                    if (deactivated > 0) {
                        log.info("Warehouse deleted: id={}", id);
                        return Mono.<Void>empty();
                    }
                    log.warn("Warehouse not found for delete: id={}", id);
                    return Mono.<Void>error(new WarehouseNotFoundException(id));
                });
    }

    private static RuntimeException translate(DataIntegrityViolationException error, UUID branchId, String code,
                                              String name) {
        String message = String.valueOf(error.getMessage());
        if (message.contains(BRANCH_FOREIGN_KEY)) {
            return new BranchNotFoundException(branchId);
        }
        if (message.contains(NAME_UNIQUE_INDEX)) {
            return new DuplicateWarehouseNameException(name);
        }
        return new DuplicateWarehouseCodeException(code);
    }

    private static Warehouse toDomain(WarehouseEntity entity) {
        return new Warehouse(entity.id(), entity.branchId(), entity.code(), entity.name(), entity.address(),
                entity.createdAt(), entity.updatedAt());
    }
}
