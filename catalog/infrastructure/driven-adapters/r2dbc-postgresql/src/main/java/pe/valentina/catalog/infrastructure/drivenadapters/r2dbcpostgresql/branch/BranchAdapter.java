package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.branch;

import java.time.Instant;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import pe.valentina.catalog.domain.model.branch.Branch;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.branch.exceptions.DuplicateBranchCodeException;
import pe.valentina.catalog.domain.model.branch.exceptions.DuplicateBranchNameException;
import pe.valentina.catalog.domain.model.branch.gateways.BranchRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Repository
public class BranchAdapter implements BranchRepository {

    private static final String NAME_UNIQUE_INDEX = "branch_name_active_uk";

    private final BranchEntityRepository repository;
    private final R2dbcEntityTemplate template;

    BranchAdapter(BranchEntityRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Mono<Branch> create(String code, String name, String address, Instant createdAt) {
        return template.insert(new BranchEntity(UUID.randomUUID(), code, name, address, true, createdAt, createdAt))
                .onErrorMap(DataIntegrityViolationException.class, error -> translate(error, code, name))
                .map(BranchAdapter::toDomain)
                .doOnNext(created -> log.info("Branch created: id={}, code={}", created.id(), created.code()));
    }

    @Override
    public Mono<Branch> findById(UUID id) {
        return repository.findByIdAndActiveTrue(id)
                .map(BranchAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding branch by id={}", id));
    }

    @Override
    public Mono<Branch> findByCode(String code) {
        return repository.findActiveByCodeIgnoreCase(code)
                .map(BranchAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding branch by code={}", code));
    }

    @Override
    public Flux<Branch> findAll() {
        return repository.findAllByActiveTrue()
                .map(BranchAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding all branches"));
    }

    @Override
    public Mono<Branch> update(Branch branch) {
        return repository.findByIdAndActiveTrue(branch.id())
                .flatMap(current -> repository.save(new BranchEntity(current.id(), branch.code(), branch.name(),
                        branch.address(), true, current.createdAt(), branch.updatedAt())))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> translate(error, branch.code(), branch.name()))
                .map(BranchAdapter::toDomain)
                .doOnNext(updated -> log.info("Branch updated: id={}, code={}", updated.id(), updated.code()))
                .switchIfEmpty(Mono.defer(() -> {
                    log.warn("Branch not found for update: id={}", branch.id());
                    return Mono.error(new BranchNotFoundException(branch.id()));
                }));
    }

    @Override
    public Mono<Void> delete(UUID id, Instant deletedAt) {
        return repository.deactivate(id, deletedAt)
                .flatMap(deactivated -> {
                    if (deactivated > 0) {
                        log.info("Branch deleted: id={}", id);
                        return Mono.<Void>empty();
                    }
                    log.warn("Branch not found for delete: id={}", id);
                    return Mono.<Void>error(new BranchNotFoundException(id));
                });
    }

    private static RuntimeException translate(DataIntegrityViolationException error, String code, String name) {
        return String.valueOf(error.getMessage()).contains(NAME_UNIQUE_INDEX)
                ? new DuplicateBranchNameException(name)
                : new DuplicateBranchCodeException(code);
    }

    private static Branch toDomain(BranchEntity entity) {
        return new Branch(entity.id(), entity.code(), entity.name(), entity.address(), entity.createdAt(),
                entity.updatedAt());
    }
}
