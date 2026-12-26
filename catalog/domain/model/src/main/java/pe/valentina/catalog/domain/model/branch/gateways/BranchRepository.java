package pe.valentina.catalog.domain.model.branch.gateways;

import java.time.Instant;
import java.util.UUID;

import pe.valentina.catalog.domain.model.branch.Branch;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface BranchRepository {

    Mono<Branch> create(String code, String name, String address, Instant createdAt);

    Mono<Branch> findById(UUID id);

    Mono<Branch> findByCode(String code);

    Flux<Branch> findAll();

    Mono<Branch> update(Branch branch);

    Mono<Void> delete(UUID id, Instant deletedAt);
}
