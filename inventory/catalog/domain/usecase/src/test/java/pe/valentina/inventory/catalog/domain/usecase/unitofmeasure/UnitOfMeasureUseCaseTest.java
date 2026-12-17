package pe.valentina.inventory.catalog.domain.usecase.unitofmeasure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.valentina.inventory.catalog.domain.model.product.gateways.ProductRepository;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureHasActiveProductsException;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class UnitOfMeasureUseCaseTest {

    private static final UnitOfMeasure KG = new UnitOfMeasure(UUID.randomUUID(), "KG", "Kilogramo");

    @Mock
    private UnitOfMeasureRepository repository;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private UnitOfMeasureUseCase useCase;

    @Test
    void createDelegatesToRepository() {
        when(repository.create("KG", "Kilogramo")).thenReturn(Mono.just(KG));

        StepVerifier.create(useCase.create("KG", "Kilogramo"))
                .expectNext(KG)
                .verifyComplete();
    }

    @Test
    void findByIdDelegatesToRepository() {
        when(repository.findById(KG.id())).thenReturn(Mono.just(KG));

        StepVerifier.create(useCase.findById(KG.id()))
                .expectNext(KG)
                .verifyComplete();
    }

    @Test
    void findByCodeDelegatesToRepository() {
        when(repository.findByCode("KG")).thenReturn(Mono.just(KG));

        StepVerifier.create(useCase.findByCode("KG"))
                .expectNext(KG)
                .verifyComplete();
    }

    @Test
    void findAllDelegatesToRepository() {
        when(repository.findAll()).thenReturn(Flux.just(KG));

        StepVerifier.create(useCase.findAll())
                .expectNext(KG)
                .verifyComplete();
    }

    @Test
    void updateDelegatesToRepository() {
        when(repository.update(KG)).thenReturn(Mono.just(KG));

        StepVerifier.create(useCase.update(KG))
                .expectNext(KG)
                .verifyComplete();
    }

    @Test
    void deleteDelegatesWhenUnitHasNoActiveProducts() {
        when(productRepository.existsByBaseUnitOfMeasureId(KG.id())).thenReturn(Mono.just(false));
        when(repository.delete(KG.id())).thenReturn(Mono.empty());

        StepVerifier.create(useCase.delete(KG.id()))
                .verifyComplete();

        verify(repository).delete(KG.id());
    }

    @Test
    void deleteRejectsUnitWithActiveProducts() {
        when(productRepository.existsByBaseUnitOfMeasureId(KG.id())).thenReturn(Mono.just(true));

        StepVerifier.create(useCase.delete(KG.id()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(UnitOfMeasureHasActiveProductsException.class)
                        .hasMessage("Unit of measure has active products: " + KG.id()))
                .verify();
        verify(repository, never()).delete(any());
    }
}
