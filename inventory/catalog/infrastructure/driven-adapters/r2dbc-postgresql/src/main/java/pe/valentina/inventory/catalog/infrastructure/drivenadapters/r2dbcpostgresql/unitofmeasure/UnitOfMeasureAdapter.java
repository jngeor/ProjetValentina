package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.unitofmeasure;

import java.util.UUID;

import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public class UnitOfMeasureAdapter implements UnitOfMeasureRepository {

    private final UnitOfMeasureEntityRepository repository;
    private final R2dbcEntityTemplate template;

    UnitOfMeasureAdapter(UnitOfMeasureEntityRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Mono<UnitOfMeasure> create(String code, String name) {
        return template.insert(new UnitOfMeasureEntity(UUID.randomUUID(), code, name, true))
                .map(UnitOfMeasureAdapter::toDomain);
    }

    @Override
    public Mono<UnitOfMeasure> findById(UUID id) {
        return repository.findByIdAndActiveTrue(id)
                .map(UnitOfMeasureAdapter::toDomain);
    }

    @Override
    public Mono<UnitOfMeasure> findByCode(String code) {
        return repository.findByCodeAndActiveTrue(code)
                .map(UnitOfMeasureAdapter::toDomain);
    }

    @Override
    public Flux<UnitOfMeasure> findAll() {
        return repository.findAllByActiveTrue()
                .map(UnitOfMeasureAdapter::toDomain);
    }

    @Override
    public Mono<UnitOfMeasure> update(UnitOfMeasure unitOfMeasure) {
        return repository.findByIdAndActiveTrue(unitOfMeasure.id())
                .flatMap(current -> repository.save(
                        new UnitOfMeasureEntity(current.id(), unitOfMeasure.code(), unitOfMeasure.name(), true)))
                .map(UnitOfMeasureAdapter::toDomain);
    }

    @Override
    public Mono<Void> delete(UUID id) {
        return repository.deactivate(id).then();
    }

    private static UnitOfMeasure toDomain(UnitOfMeasureEntity entity) {
        return new UnitOfMeasure(entity.id(), entity.code(), entity.name());
    }
}
