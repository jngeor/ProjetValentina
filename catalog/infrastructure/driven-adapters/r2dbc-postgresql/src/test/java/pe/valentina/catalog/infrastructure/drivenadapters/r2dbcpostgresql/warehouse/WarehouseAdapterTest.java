package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.warehouse;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import pe.valentina.catalog.domain.model.branch.Branch;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.branch.gateways.BranchRepository;
import pe.valentina.catalog.domain.model.warehouse.Warehouse;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseNotFoundException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.DuplicateWarehouseCodeException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.DuplicateWarehouseNameException;
import reactor.test.StepVerifier;

@SpringBootTest
@Testcontainers
class WarehouseAdapterTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00.123456Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-10T08:15:00.654321Z");
    private static final Instant DELETED_AT = Instant.parse("2026-12-24T15:30:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private WarehouseAdapter adapter;

    @Autowired
    private WarehouseEntityRepository repository;

    @Autowired
    private BranchRepository branches;

    @Autowired
    private R2dbcEntityTemplate template;

    private Branch lima;
    private Branch arequipa;

    @BeforeEach
    void setUp() {
        repository.deleteAll().block();
        template.getDatabaseClient().sql("DELETE FROM branch").then().block();
        lima = branches.create("SUC-001", "Lima Centro", null, CREATED_AT).block();
        arequipa = branches.create("SUC-002", "Arequipa", null, CREATED_AT).block();
    }

    @Test
    void createGeneratesIdAndPersistsAsActiveWithAuditDates() {
        StepVerifier.create(adapter.create(lima.id(), "ALM-001", "Principal", "Jr. de la Unión 100", CREATED_AT))
                .assertNext(created -> {
                    assertThat(created.id()).isNotNull();
                    assertThat(created.id().version()).isEqualTo(4);
                    assertThat(created.branchId()).isEqualTo(lima.id());
                    assertThat(created.code()).isEqualTo("ALM-001");
                    assertThat(created.name()).isEqualTo("Principal");
                    assertThat(created.address()).isEqualTo("Jr. de la Unión 100");
                    assertThat(created.createdAt()).isEqualTo(CREATED_AT);
                    assertThat(created.updatedAt()).isEqualTo(CREATED_AT);
                })
                .verifyComplete();

        StepVerifier.create(repository.findAll())
                .assertNext(entity -> assertThat(entity.active()).isTrue())
                .verifyComplete();
    }

    @Test
    void createAllowsMissingAddress() {
        StepVerifier.create(adapter.create(lima.id(), "ALM-001", "Principal", null, CREATED_AT))
                .assertNext(created -> assertThat(created.address()).isNull())
                .verifyComplete();
    }

    @Test
    void createAllowsCodeAndNameOfDeactivatedWarehouse() {
        Warehouse deactivated = create("ALM-001", "Principal");
        adapter.delete(deactivated.id(), DELETED_AT).block();

        StepVerifier.create(adapter.create(lima.id(), "ALM-001", "Principal", null, CREATED_AT))
                .assertNext(created -> assertThat(created.id()).isNotEqualTo(deactivated.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsDuplicateActiveCodeIgnoringCase() {
        create("ALM-001", "Principal");

        StepVerifier.create(adapter.create(lima.id(), "alm-001", "Devoluciones", null, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateWarehouseCodeException.class)
                        .hasMessage("Warehouse code already exists: alm-001"))
                .verify();
    }

    @Test
    void createRejectsDuplicateActiveNameIgnoringCase() {
        create("ALM-001", "Principal");

        StepVerifier.create(adapter.create(lima.id(), "ALM-002", "PRINCIPAL", null, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateWarehouseNameException.class)
                        .hasMessage("Warehouse name already exists in the branch: PRINCIPAL"))
                .verify();
    }

    @Test
    void createRejectsDuplicateActiveCodeInAnotherBranch() {
        create("ALM-001", "Principal");

        StepVerifier.create(adapter.create(arequipa.id(), "ALM-001", "Principal", null, CREATED_AT))
                .expectError(DuplicateWarehouseCodeException.class)
                .verify();
    }

    @Test
    void createAllowsSameNameInAnotherBranch() {
        create("ALM-001", "Principal");

        StepVerifier.create(adapter.create(arequipa.id(), "ALM-002", "Principal", null, CREATED_AT))
                .assertNext(created -> assertThat(created.branchId()).isEqualTo(arequipa.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsMissingBranch() {
        UUID branchId = UUID.randomUUID();

        StepVerifier.create(adapter.create(branchId, "ALM-001", "Principal", null, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BranchNotFoundException.class)
                        .hasMessage("Branch not found: " + branchId))
                .verify();
    }

    @Test
    void findByBranchIdReturnsOnlyActiveWarehousesOfTheBranch() {
        Warehouse principal = create("ALM-001", "Principal");
        Warehouse devoluciones = create("ALM-002", "Devoluciones");
        adapter.delete(devoluciones.id(), DELETED_AT).block();
        adapter.create(arequipa.id(), "ALM-003", "Principal", null, CREATED_AT).block();

        StepVerifier.create(adapter.findByBranchId(lima.id()))
                .expectNext(principal)
                .verifyComplete();
    }

    @Test
    void existsByBranchIdConsidersOnlyActiveWarehouses() {
        Warehouse principal = create("ALM-001", "Principal");

        StepVerifier.create(adapter.existsByBranchId(lima.id()))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(adapter.existsByBranchId(arequipa.id()))
                .expectNext(false)
                .verifyComplete();

        adapter.delete(principal.id(), DELETED_AT).block();

        StepVerifier.create(adapter.existsByBranchId(lima.id()))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void findByIdReturnsActiveWarehouse() {
        Warehouse created = create("ALM-001", "Principal");

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findByIdIgnoresMissingWarehouse() {
        StepVerifier.create(adapter.findById(UUID.randomUUID()))
                .verifyComplete();
    }

    @Test
    void findByCodeIgnoresCase() {
        Warehouse created = create("ALM-001", "Principal");

        StepVerifier.create(adapter.findByCode("alm-001"))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findByCodeIgnoresDeactivatedWarehouse() {
        Warehouse created = create("ALM-001", "Principal");
        adapter.delete(created.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findByCode("ALM-001"))
                .verifyComplete();
    }

    @Test
    void findAllReturnsOnlyActiveWarehouses() {
        Warehouse principal = create("ALM-001", "Principal");
        Warehouse devoluciones = create("ALM-002", "Devoluciones");
        adapter.delete(devoluciones.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findAll())
                .expectNext(principal)
                .verifyComplete();
    }

    @Test
    void updateChangesNameAndAddressKeepingCreatedAt() {
        Warehouse created = create("ALM-001", "Principal");
        Warehouse expected = new Warehouse(created.id(), lima.id(), "ALM-001", "Central", "Av. Túpac Amaru 200",
                CREATED_AT,
                UPDATED_AT);

        StepVerifier.create(adapter.update(new Warehouse(created.id(), lima.id(), "ALM-001", "Central",
                        "Av. Túpac Amaru 200",
                        null, UPDATED_AT)))
                .expectNext(expected)
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(expected)
                .verifyComplete();
    }

    @Test
    void updateRejectsDuplicateActiveNameIgnoringCase() {
        create("ALM-001", "Principal");
        Warehouse devoluciones = create("ALM-002", "Devoluciones");

        StepVerifier.create(adapter.update(new Warehouse(devoluciones.id(), lima.id(), "ALM-002", "principal", null,
                        null,
                        UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateWarehouseNameException.class)
                        .hasMessage("Warehouse name already exists in the branch: principal"))
                .verify();
    }

    @Test
    void updateFailsForInactiveWarehouse() {
        Warehouse created = create("ALM-001", "Principal");
        adapter.delete(created.id(), DELETED_AT).block();

        StepVerifier.create(adapter.update(new Warehouse(created.id(), lima.id(), "ALM-001", "Otra", null, null,
                        UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(WarehouseNotFoundException.class)
                        .hasMessage("Warehouse not found: " + created.id()))
                .verify();
    }

    @Test
    void deleteDeactivatesWarehouseWithoutRemovingRowAndStampsUpdatedAt() {
        Warehouse created = create("ALM-001", "Principal");

        StepVerifier.create(adapter.delete(created.id(), DELETED_AT))
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .verifyComplete();
        StepVerifier.create(repository.findById(created.id()))
                .assertNext(entity -> {
                    assertThat(entity.active()).isFalse();
                    assertThat(entity.createdAt()).isEqualTo(CREATED_AT);
                    assertThat(entity.updatedAt()).isEqualTo(DELETED_AT);
                })
                .verifyComplete();
    }

    @Test
    void deleteFailsForMissingWarehouse() {
        UUID id = UUID.randomUUID();

        StepVerifier.create(adapter.delete(id, DELETED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(WarehouseNotFoundException.class)
                        .hasMessage("Warehouse not found: " + id))
                .verify();
    }

    private Warehouse create(String code, String name) {
        return adapter.create(lima.id(), code, name, null, CREATED_AT).block();
    }
}
