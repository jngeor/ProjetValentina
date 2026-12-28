package pe.valentina.catalog.domain.usecase.warehouse;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.branch.gateways.BranchRepository;
import pe.valentina.catalog.domain.model.warehouse.Warehouse;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseBranchChangeNotAllowedException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseCodeChangeNotAllowedException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseNotFoundException;
import pe.valentina.catalog.domain.model.warehouse.gateways.WarehouseRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Warehouse operations plus the rules of ADR 0022: the branch must exist, and code and branch cannot change after
 * creation.
 * The use case stamps createdAt/updatedAt with the server clock (ADR 0018).
 */
@RequiredArgsConstructor
public class WarehouseUseCase {

    private final WarehouseRepository repository;
    private final BranchRepository branchRepository;
    private final Clock clock;

    public Mono<Warehouse> create(UUID branchId, String code, String name, String address) {
        return requireBranch(branchId)
                .then(Mono.defer(() -> repository.create(branchId, code, name, address, clock.instant())));
    }

    public Mono<Warehouse> findById(UUID id) {
        return repository.findById(id);
    }

    public Mono<Warehouse> findByCode(String code) {
        return repository.findByCode(code);
    }

    public Flux<Warehouse> findAll() {
        return repository.findAll();
    }

    public Flux<Warehouse> findByBranchId(UUID branchId) {
        return requireBranch(branchId)
                .thenMany(Flux.defer(() -> repository.findByBranchId(branchId)));
    }

    public Mono<Warehouse> update(Warehouse warehouse) {
        return repository.findById(warehouse.id())
                .switchIfEmpty(Mono.error(() -> new WarehouseNotFoundException(warehouse.id())))
                .flatMap(current -> {
                    if (!Objects.equals(current.code(), warehouse.code())) {
                        return Mono.error(new WarehouseCodeChangeNotAllowedException(warehouse.id()));
                    }
                    if (!Objects.equals(current.branchId(), warehouse.branchId())) {
                        return Mono.error(new WarehouseBranchChangeNotAllowedException(warehouse.id()));
                    }
                    return repository.update(new Warehouse(warehouse.id(), warehouse.branchId(), warehouse.code(),
                            warehouse.name(), warehouse.address(), warehouse.createdAt(), clock.instant()));
                });
    }

    public Mono<Void> delete(UUID id) {
        return repository.delete(id, clock.instant());
    }

    private Mono<Void> requireBranch(UUID branchId) {
        return branchRepository.findById(branchId)
                .switchIfEmpty(Mono.error(() -> new BranchNotFoundException(branchId)))
                .then();
    }
}
