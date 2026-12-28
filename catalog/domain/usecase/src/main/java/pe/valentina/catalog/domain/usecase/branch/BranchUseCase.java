package pe.valentina.catalog.domain.usecase.branch;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import pe.valentina.catalog.domain.model.branch.Branch;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchCodeChangeNotAllowedException;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchHasActiveWarehousesException;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.branch.gateways.BranchRepository;
import pe.valentina.catalog.domain.model.warehouse.gateways.WarehouseRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Branch operations; the code cannot change after creation (ADR 0021) and a branch with active warehouses
 * cannot be deleted (ADR 0022).
 * The use case stamps createdAt/updatedAt with the server clock (ADR 0018).
 */
@RequiredArgsConstructor
public class BranchUseCase {

    private final BranchRepository repository;
    private final WarehouseRepository warehouseRepository;
    private final Clock clock;

    public Mono<Branch> create(String code, String name, String address) {
        return repository.create(code, name, address, clock.instant());
    }

    public Mono<Branch> findById(UUID id) {
        return repository.findById(id);
    }

    public Mono<Branch> findByCode(String code) {
        return repository.findByCode(code);
    }

    public Flux<Branch> findAll() {
        return repository.findAll();
    }

    public Mono<Branch> update(Branch branch) {
        return repository.findById(branch.id())
                .switchIfEmpty(Mono.error(() -> new BranchNotFoundException(branch.id())))
                .flatMap(current -> Objects.equals(current.code(), branch.code())
                        ? repository.update(new Branch(branch.id(), branch.code(), branch.name(), branch.address(),
                                branch.createdAt(), clock.instant()))
                        : Mono.error(new BranchCodeChangeNotAllowedException(branch.id())));
    }

    public Mono<Void> delete(UUID id) {
        return warehouseRepository.existsByBranchId(id)
                .flatMap(hasWarehouses -> hasWarehouses
                        ? Mono.<Void>error(new BranchHasActiveWarehousesException(id))
                        : repository.delete(id, clock.instant()));
    }
}
