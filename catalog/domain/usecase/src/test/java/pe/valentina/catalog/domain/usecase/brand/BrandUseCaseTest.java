package pe.valentina.catalog.domain.usecase.brand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.valentina.catalog.domain.model.brand.Brand;
import pe.valentina.catalog.domain.model.brand.exceptions.BrandHasActiveProductsException;
import pe.valentina.catalog.domain.model.brand.gateways.BrandRepository;
import pe.valentina.catalog.domain.model.product.gateways.ProductRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class BrandUseCaseTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-24T15:30:00Z");
    private static final Brand COSTENO = new Brand(UUID.randomUUID(), "Costeño", CREATED_AT, CREATED_AT);

    @Mock
    private BrandRepository repository;

    @Mock
    private ProductRepository productRepository;

    private BrandUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new BrandUseCase(repository, productRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createDelegatesWithServerTime() {
        when(repository.create("Costeño", NOW)).thenReturn(Mono.just(COSTENO));

        StepVerifier.create(useCase.create("Costeño"))
                .expectNext(COSTENO)
                .verifyComplete();
    }

    @Test
    void findByIdDelegatesToRepository() {
        when(repository.findById(COSTENO.id())).thenReturn(Mono.just(COSTENO));

        StepVerifier.create(useCase.findById(COSTENO.id()))
                .expectNext(COSTENO)
                .verifyComplete();
    }

    @Test
    void findAllDelegatesToRepository() {
        when(repository.findAll()).thenReturn(Flux.just(COSTENO));

        StepVerifier.create(useCase.findAll())
                .expectNext(COSTENO)
                .verifyComplete();
    }

    @Test
    void updateStampsUpdatedAtWithServerTime() {
        Brand stamped = new Brand(COSTENO.id(), "Costeño Premium", null, NOW);
        Brand updated = new Brand(COSTENO.id(), "Costeño Premium", CREATED_AT, NOW);
        when(repository.update(stamped)).thenReturn(Mono.just(updated));

        StepVerifier.create(useCase.update(new Brand(COSTENO.id(), "Costeño Premium", null, null)))
                .expectNext(updated)
                .verifyComplete();
    }

    @Test
    void deleteDelegatesWhenBrandHasNoActiveProducts() {
        when(productRepository.existsByBrandId(COSTENO.id())).thenReturn(Mono.just(false));
        when(repository.delete(COSTENO.id(), NOW)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.delete(COSTENO.id()))
                .verifyComplete();

        verify(repository).delete(COSTENO.id(), NOW);
    }

    @Test
    void deleteRejectsBrandWithActiveProducts() {
        when(productRepository.existsByBrandId(COSTENO.id())).thenReturn(Mono.just(true));

        StepVerifier.create(useCase.delete(COSTENO.id()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BrandHasActiveProductsException.class)
                        .hasMessage("Brand has active products: " + COSTENO.id()))
                .verify();
        verify(repository, never()).delete(any(), any());
    }
}
