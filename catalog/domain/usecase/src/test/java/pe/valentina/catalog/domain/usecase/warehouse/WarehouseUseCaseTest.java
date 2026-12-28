package pe.valentina.catalog.domain.usecase.warehouse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.branch.gateways.BranchRepository;
import pe.valentina.catalog.domain.model.warehouse.Warehouse;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseBranchChangeNotAllowedException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseCodeChangeNotAllowedException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseNotFoundException;
import pe.valentina.catalog.domain.model.warehouse.gateways.WarehouseRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class WarehouseUseCaseTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-26T15:30:00Z");
    private static final Branch LIMA = new Branch(UUID.randomUUID(), "SUC-001", "Lima Centro", null, CREATED_AT,
            CREATED_AT);
    private static final Warehouse PRINCIPAL = new Warehouse(UUID.randomUUID(), LIMA.id(), "ALM-001", "Principal",
            "Av. Argentina 300", CREATED_AT, CREATED_AT);

    @Mock
    private WarehouseRepository repository;

    @Mock
    private BranchRepository branchRepository;

    private WarehouseUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new WarehouseUseCase(repository, branchRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createDelegatesWithServerTimeWhenBranchExists() {
        when(branchRepository.findById(LIMA.id())).thenReturn(Mono.just(LIMA));
        when(repository.create(LIMA.id(), "ALM-001", "Principal", "Av. Argentina 300", NOW))
                .thenReturn(Mono.just(PRINCIPAL));

        StepVerifier.create(useCase.create(LIMA.id(), "ALM-001", "Principal", "Av. Argentina 300"))
                .expectNext(PRINCIPAL)
                .verifyComplete();
    }

    @Test
    void createRejectsMissingBranch() {
        when(branchRepository.findById(LIMA.id())).thenReturn(Mono.empty());

        StepVerifier.create(useCase.create(LIMA.id(), "ALM-001", "Principal", null))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BranchNotFoundException.class)
                        .hasMessage("Branch not found: " + LIMA.id()))
                .verify();
        verifyNoInteractions(repository);
    }

    @Test
    void findByIdDelegatesToRepository() {
        when(repository.findById(PRINCIPAL.id())).thenReturn(Mono.just(PRINCIPAL));

        StepVerifier.create(useCase.findById(PRINCIPAL.id()))
                .expectNext(PRINCIPAL)
                .verifyComplete();
    }

    @Test
    void findByCodeDelegatesToRepository() {
        when(repository.findByCode("alm-001")).thenReturn(Mono.just(PRINCIPAL));

        StepVerifier.create(useCase.findByCode("alm-001"))
                .expectNext(PRINCIPAL)
                .verifyComplete();
    }

    @Test
    void findAllDelegatesToRepository() {
        when(repository.findAll()).thenReturn(Flux.just(PRINCIPAL));

        StepVerifier.create(useCase.findAll())
                .expectNext(PRINCIPAL)
                .verifyComplete();
    }

    @Test
    void findByBranchIdReturnsWarehousesOfTheBranch() {
        when(branchRepository.findById(LIMA.id())).thenReturn(Mono.just(LIMA));
        when(repository.findByBranchId(LIMA.id())).thenReturn(Flux.just(PRINCIPAL));

        StepVerifier.create(useCase.findByBranchId(LIMA.id()))
                .expectNext(PRINCIPAL)
                .verifyComplete();
    }

    @Test
    void findByBranchIdRejectsMissingBranch() {
        when(branchRepository.findById(LIMA.id())).thenReturn(Mono.empty());

        StepVerifier.create(useCase.findByBranchId(LIMA.id()))
                .expectError(BranchNotFoundException.class)
                .verify();
        verifyNoInteractions(repository);
    }

    @Test
    void updateStampsUpdatedAtWithServerTime() {
        Warehouse stamped = new Warehouse(PRINCIPAL.id(), LIMA.id(), "ALM-001", "Central", null, null, NOW);
        Warehouse updated = new Warehouse(PRINCIPAL.id(), LIMA.id(), "ALM-001", "Central", null, CREATED_AT, NOW);
        when(repository.findById(PRINCIPAL.id())).thenReturn(Mono.just(PRINCIPAL));
        when(repository.update(stamped)).thenReturn(Mono.just(updated));

        StepVerifier.create(useCase.update(
                        new Warehouse(PRINCIPAL.id(), LIMA.id(), "ALM-001", "Central", null, null, null)))
                .expectNext(updated)
                .verifyComplete();
    }

    @Test
    void updateRejectsCodeChange() {
        when(repository.findById(PRINCIPAL.id())).thenReturn(Mono.just(PRINCIPAL));

        StepVerifier.create(useCase.update(
                        new Warehouse(PRINCIPAL.id(), LIMA.id(), "ALM-002", "Principal", null, null, null)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(WarehouseCodeChangeNotAllowedException.class)
                        .hasMessage("Warehouse code cannot be changed: " + PRINCIPAL.id()))
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateRejectsBranchChange() {
        when(repository.findById(PRINCIPAL.id())).thenReturn(Mono.just(PRINCIPAL));

        StepVerifier.create(useCase.update(
                        new Warehouse(PRINCIPAL.id(), UUID.randomUUID(), "ALM-001", "Principal", null, null, null)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(WarehouseBranchChangeNotAllowedException.class)
                        .hasMessage("Warehouse branch cannot be changed: " + PRINCIPAL.id()))
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateFailsWhenWarehouseDoesNotExist() {
        when(repository.findById(PRINCIPAL.id())).thenReturn(Mono.empty());

        StepVerifier.create(useCase.update(PRINCIPAL))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(WarehouseNotFoundException.class)
                        .hasMessage("Warehouse not found: " + PRINCIPAL.id()))
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void deleteDelegatesWithServerTime() {
        when(repository.delete(PRINCIPAL.id(), NOW)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.delete(PRINCIPAL.id()))
                .verifyComplete();

        verify(repository).delete(PRINCIPAL.id(), NOW);
    }
}
