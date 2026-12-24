package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.brand;

import java.time.Instant;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import pe.valentina.catalog.domain.model.brand.Brand;
import pe.valentina.catalog.domain.model.brand.exceptions.BrandNotFoundException;
import pe.valentina.catalog.domain.model.brand.exceptions.DuplicateBrandNameException;
import pe.valentina.catalog.domain.model.brand.gateways.BrandRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Repository
public class BrandAdapter implements BrandRepository {

    private final BrandEntityRepository repository;
    private final R2dbcEntityTemplate template;

    BrandAdapter(BrandEntityRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Mono<Brand> create(String name, Instant createdAt) {
        return template.insert(new BrandEntity(UUID.randomUUID(), name, true, createdAt, createdAt))
                .onErrorMap(DataIntegrityViolationException.class, error -> new DuplicateBrandNameException(name))
                .map(BrandAdapter::toDomain)
                .doOnNext(created -> log.info("Brand created: id={}, name={}", created.id(), created.name()));
    }

    @Override
    public Mono<Brand> findById(UUID id) {
        return repository.findByIdAndActiveTrue(id)
                .map(BrandAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding brand by id={}", id));
    }

    @Override
    public Flux<Brand> findAll() {
        return repository.findAllByActiveTrue()
                .map(BrandAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding all brands"));
    }

    @Override
    public Mono<Brand> update(Brand brand) {
        return repository.findByIdAndActiveTrue(brand.id())
                .flatMap(current -> repository.save(
                        new BrandEntity(current.id(), brand.name(), true, current.createdAt(), brand.updatedAt())))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> new DuplicateBrandNameException(brand.name()))
                .map(BrandAdapter::toDomain)
                .doOnNext(updated -> log.info("Brand updated: id={}, name={}", updated.id(), updated.name()))
                .switchIfEmpty(Mono.defer(() -> {
                    log.warn("Brand not found for update: id={}", brand.id());
                    return Mono.error(new BrandNotFoundException(brand.id()));
                }));
    }

    @Override
    public Mono<Void> delete(UUID id, Instant deletedAt) {
        return repository.deactivate(id, deletedAt)
                .flatMap(deactivated -> {
                    if (deactivated > 0) {
                        log.info("Brand deleted: id={}", id);
                        return Mono.<Void>empty();
                    }
                    log.warn("Brand not found for delete: id={}", id);
                    return Mono.<Void>error(new BrandNotFoundException(id));
                });
    }

    private static Brand toDomain(BrandEntity entity) {
        return new Brand(entity.id(), entity.name(), entity.createdAt(), entity.updatedAt());
    }
}
