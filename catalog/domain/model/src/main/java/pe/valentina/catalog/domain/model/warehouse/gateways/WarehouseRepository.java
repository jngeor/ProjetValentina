package pe.valentina.catalog.domain.model.warehouse.gateways;

import java.time.Instant;
import java.util.UUID;

import pe.valentina.catalog.domain.model.warehouse.Warehouse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface WarehouseRepository {

    Mono<Warehouse> create(UUID branchId, String code, String name, String address, Instant createdAt);

    Mono<Warehouse> findById(UUID id);

    Mono<Warehouse> findByCode(String code);

    Flux<Warehouse> findAll();

    Flux<Warehouse> findByBranchId(UUID branchId);

    Mono<Boolean> existsByBranchId(UUID branchId);

    Mono<Warehouse> update(Warehouse warehouse);

    Mono<Void> delete(UUID id, Instant deletedAt);
}
