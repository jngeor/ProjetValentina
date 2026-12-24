package pe.valentina.catalog.domain.usecase.brand;

import java.time.Clock;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import pe.valentina.catalog.domain.model.brand.Brand;
import pe.valentina.catalog.domain.model.brand.exceptions.BrandHasActiveProductsException;
import pe.valentina.catalog.domain.model.brand.gateways.BrandRepository;
import pe.valentina.catalog.domain.model.product.gateways.ProductRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Brand operations; a brand with active products cannot be deleted (ADR 0020).
 * The use case stamps createdAt/updatedAt with the server clock (ADR 0018).
 */
@RequiredArgsConstructor
public class BrandUseCase {

    private final BrandRepository repository;
    private final ProductRepository productRepository;
    private final Clock clock;

    public Mono<Brand> create(String name) {
        return repository.create(name, clock.instant());
    }

    public Mono<Brand> findById(UUID id) {
        return repository.findById(id);
    }

    public Flux<Brand> findAll() {
        return repository.findAll();
    }

    public Mono<Brand> update(Brand brand) {
        return repository.update(new Brand(brand.id(), brand.name(), brand.createdAt(), clock.instant()));
    }

    public Mono<Void> delete(UUID id) {
        return productRepository.existsByBrandId(id)
                .flatMap(hasProducts -> hasProducts
                        ? Mono.<Void>error(new BrandHasActiveProductsException(id))
                        : repository.delete(id, clock.instant()));
    }
}
