package pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways;

import java.time.Instant;
import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UnitOfMeasureRepository {

    Mono<UnitOfMeasure> create(String code, String name, Instant createdAt);

    Mono<UnitOfMeasure> findById(UUID id);

    Mono<UnitOfMeasure> findByCode(String code);

    Flux<UnitOfMeasure> findAll();

    Mono<UnitOfMeasure> update(UnitOfMeasure unitOfMeasure);

    Mono<Void> delete(UUID id, Instant deletedAt);
}
