package pe.valentina.inventory.catalog.domain.usecase.unitofmeasure;

import java.time.Clock;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import pe.valentina.inventory.catalog.domain.model.product.gateways.ProductRepository;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureHasActiveProductsException;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Unit of measure operations; the use case stamps createdAt/updatedAt with the server clock (ADR 0018).
 */
@RequiredArgsConstructor
public class UnitOfMeasureUseCase {

    private final UnitOfMeasureRepository repository;
    private final ProductRepository productRepository;
    private final Clock clock;

    public Mono<UnitOfMeasure> create(String code, String name) {
        return repository.create(code, name, clock.instant());
    }

    public Mono<UnitOfMeasure> findById(UUID id) {
        return repository.findById(id);
    }

    public Mono<UnitOfMeasure> findByCode(String code) {
        return repository.findByCode(code);
    }

    public Flux<UnitOfMeasure> findAll() {
        return repository.findAll();
    }

    public Mono<UnitOfMeasure> update(UnitOfMeasure unitOfMeasure) {
        return repository.update(new UnitOfMeasure(unitOfMeasure.id(), unitOfMeasure.code(), unitOfMeasure.name(),
                unitOfMeasure.createdAt(), clock.instant()));
    }

    public Mono<Void> delete(UUID id) {
        return productRepository.existsByBaseUnitOfMeasureId(id)
                .flatMap(hasProducts -> hasProducts
                        ? Mono.<Void>error(new UnitOfMeasureHasActiveProductsException(id))
                        : repository.delete(id, clock.instant()));
    }
}
