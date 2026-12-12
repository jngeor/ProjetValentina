package pe.valentina.inventory.catalog.domain.usecase.unitofmeasure;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import pe.valentina.inventory.catalog.domain.model.product.gateways.ProductRepository;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureHasActiveProductsException;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RequiredArgsConstructor
public class UnitOfMeasureUseCase {

    private final UnitOfMeasureRepository repository;
    private final ProductRepository productRepository;

    public Mono<UnitOfMeasure> create(String code, String name) {
        return repository.create(code, name);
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
        return repository.update(unitOfMeasure);
    }

    public Mono<Void> delete(UUID id) {
        return productRepository.existsByBaseUnitOfMeasureId(id)
                .flatMap(hasProducts -> hasProducts
                        ? Mono.<Void>error(new UnitOfMeasureHasActiveProductsException(id))
                        : repository.delete(id));
    }
}
