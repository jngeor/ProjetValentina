package pe.valentina.catalog.domain.model.brand.gateways;

import java.time.Instant;
import java.util.UUID;

import pe.valentina.catalog.domain.model.brand.Brand;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface BrandRepository {

    Mono<Brand> create(String name, Instant createdAt);

    Mono<Brand> findById(UUID id);

    Flux<Brand> findAll();

    Mono<Brand> update(Brand brand);

    Mono<Void> delete(UUID id, Instant deletedAt);
}
