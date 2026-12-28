package pe.valentina.catalog.domain.usecase.branch;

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
import pe.valentina.catalog.domain.model.branch.Branch;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchCodeChangeNotAllowedException;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchHasActiveWarehousesException;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.branch.gateways.BranchRepository;
import pe.valentina.catalog.domain.model.warehouse.gateways.WarehouseRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class BranchUseCaseTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-26T15:30:00Z");
    private static final Branch LIMA = new Branch(UUID.randomUUID(), "SUC-001", "Lima Centro", "Jr. de la Unión 100",
            CREATED_AT, CREATED_AT);

    @Mock
    private BranchRepository repository;

    @Mock
    private WarehouseRepository warehouseRepository;

    private BranchUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new BranchUseCase(repository, warehouseRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createDelegatesWithServerTime() {
        when(repository.create("SUC-001", "Lima Centro", "Jr. de la Unión 100", NOW)).thenReturn(Mono.just(LIMA));

        StepVerifier.create(useCase.create("SUC-001", "Lima Centro", "Jr. de la Unión 100"))
                .expectNext(LIMA)
                .verifyComplete();
    }

    @Test
    void findByIdDelegatesToRepository() {
        when(repository.findById(LIMA.id())).thenReturn(Mono.just(LIMA));

        StepVerifier.create(useCase.findById(LIMA.id()))
                .expectNext(LIMA)
                .verifyComplete();
    }

    @Test
    void findByCodeDelegatesToRepository() {
        when(repository.findByCode("suc-001")).thenReturn(Mono.just(LIMA));

        StepVerifier.create(useCase.findByCode("suc-001"))
                .expectNext(LIMA)
                .verifyComplete();
    }

    @Test
    void findAllDelegatesToRepository() {
        when(repository.findAll()).thenReturn(Flux.just(LIMA));

        StepVerifier.create(useCase.findAll())
                .expectNext(LIMA)
                .verifyComplete();
    }

    @Test
    void updateStampsUpdatedAtWithServerTime() {
        Branch stamped = new Branch(LIMA.id(), "SUC-001", "Lima Norte", null, null, NOW);
        Branch updated = new Branch(LIMA.id(), "SUC-001", "Lima Norte", null, CREATED_AT, NOW);
        when(repository.findById(LIMA.id())).thenReturn(Mono.just(LIMA));
        when(repository.update(stamped)).thenReturn(Mono.just(updated));

        StepVerifier.create(useCase.update(new Branch(LIMA.id(), "SUC-001", "Lima Norte", null, null, null)))
                .expectNext(updated)
                .verifyComplete();
    }

    @Test
    void updateRejectsCodeChange() {
        when(repository.findById(LIMA.id())).thenReturn(Mono.just(LIMA));

        StepVerifier.create(useCase.update(new Branch(LIMA.id(), "SUC-002", "Lima Centro", null, null, null)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BranchCodeChangeNotAllowedException.class)
                        .hasMessage("Branch code cannot be changed: " + LIMA.id()))
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateFailsWhenBranchDoesNotExist() {
        when(repository.findById(LIMA.id())).thenReturn(Mono.empty());

        StepVerifier.create(useCase.update(LIMA))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BranchNotFoundException.class)
                        .hasMessage("Branch not found: " + LIMA.id()))
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void deleteDelegatesWhenBranchHasNoActiveWarehouses() {
        when(warehouseRepository.existsByBranchId(LIMA.id())).thenReturn(Mono.just(false));
        when(repository.delete(LIMA.id(), NOW)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.delete(LIMA.id()))
                .verifyComplete();

        verify(repository).delete(LIMA.id(), NOW);
    }

    @Test
    void deleteRejectsBranchWithActiveWarehouses() {
        when(warehouseRepository.existsByBranchId(LIMA.id())).thenReturn(Mono.just(true));

        StepVerifier.create(useCase.delete(LIMA.id()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BranchHasActiveWarehousesException.class)
                        .hasMessage("Branch has active warehouses: " + LIMA.id()))
                .verify();
        verify(repository, never()).delete(any(), any());
    }
}
