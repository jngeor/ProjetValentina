package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.branch;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import pe.valentina.catalog.domain.model.branch.Branch;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.branch.exceptions.DuplicateBranchCodeException;
import pe.valentina.catalog.domain.model.branch.exceptions.DuplicateBranchNameException;
import reactor.test.StepVerifier;

@SpringBootTest
@Testcontainers
class BranchAdapterTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00.123456Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-10T08:15:00.654321Z");
    private static final Instant DELETED_AT = Instant.parse("2026-12-24T15:30:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private BranchAdapter adapter;

    @Autowired
    private BranchEntityRepository repository;

    @BeforeEach
    void cleanTable() {
        repository.deleteAll().block();
    }

    @Test
    void createGeneratesIdAndPersistsAsActiveWithAuditDates() {
        StepVerifier.create(adapter.create("SUC-001", "Lima Centro", "Jr. de la Unión 100", CREATED_AT))
                .assertNext(created -> {
                    assertThat(created.id()).isNotNull();
                    assertThat(created.id().version()).isEqualTo(4);
                    assertThat(created.code()).isEqualTo("SUC-001");
                    assertThat(created.name()).isEqualTo("Lima Centro");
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
        StepVerifier.create(adapter.create("SUC-001", "Lima Centro", null, CREATED_AT))
                .assertNext(created -> assertThat(created.address()).isNull())
                .verifyComplete();
    }

    @Test
    void createAllowsCodeAndNameOfDeactivatedBranch() {
        Branch deactivated = create("SUC-001", "Lima Centro");
        adapter.delete(deactivated.id(), DELETED_AT).block();

        StepVerifier.create(adapter.create("SUC-001", "Lima Centro", null, CREATED_AT))
                .assertNext(created -> assertThat(created.id()).isNotEqualTo(deactivated.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsDuplicateActiveCodeIgnoringCase() {
        create("SUC-001", "Lima Centro");

        StepVerifier.create(adapter.create("suc-001", "Arequipa", null, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateBranchCodeException.class)
                        .hasMessage("Branch code already exists: suc-001"))
                .verify();
    }

    @Test
    void createRejectsDuplicateActiveNameIgnoringCase() {
        create("SUC-001", "Lima Centro");

        StepVerifier.create(adapter.create("SUC-002", "LIMA CENTRO", null, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateBranchNameException.class)
                        .hasMessage("Branch name already exists: LIMA CENTRO"))
                .verify();
    }

    @Test
    void findByIdReturnsActiveBranch() {
        Branch created = create("SUC-001", "Lima Centro");

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findByIdIgnoresMissingBranch() {
        StepVerifier.create(adapter.findById(UUID.randomUUID()))
                .verifyComplete();
    }

    @Test
    void findByCodeIgnoresCase() {
        Branch created = create("SUC-001", "Lima Centro");

        StepVerifier.create(adapter.findByCode("suc-001"))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findByCodeIgnoresDeactivatedBranch() {
        Branch created = create("SUC-001", "Lima Centro");
        adapter.delete(created.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findByCode("SUC-001"))
                .verifyComplete();
    }

    @Test
    void findAllReturnsOnlyActiveBranches() {
        Branch lima = create("SUC-001", "Lima Centro");
        Branch arequipa = create("SUC-002", "Arequipa");
        adapter.delete(arequipa.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findAll())
                .expectNext(lima)
                .verifyComplete();
    }

    @Test
    void updateChangesNameAndAddressKeepingCreatedAt() {
        Branch created = create("SUC-001", "Lima Centro");
        Branch expected = new Branch(created.id(), "SUC-001", "Lima Norte", "Av. Túpac Amaru 200", CREATED_AT,
                UPDATED_AT);

        StepVerifier.create(adapter.update(new Branch(created.id(), "SUC-001", "Lima Norte", "Av. Túpac Amaru 200",
                        null, UPDATED_AT)))
                .expectNext(expected)
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(expected)
                .verifyComplete();
    }

    @Test
    void updateRejectsDuplicateActiveNameIgnoringCase() {
        create("SUC-001", "Lima Centro");
        Branch arequipa = create("SUC-002", "Arequipa");

        StepVerifier.create(adapter.update(new Branch(arequipa.id(), "SUC-002", "lima centro", null, null,
                        UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateBranchNameException.class)
                        .hasMessage("Branch name already exists: lima centro"))
                .verify();
    }

    @Test
    void updateFailsForInactiveBranch() {
        Branch created = create("SUC-001", "Lima Centro");
        adapter.delete(created.id(), DELETED_AT).block();

        StepVerifier.create(adapter.update(new Branch(created.id(), "SUC-001", "Otra", null, null, UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BranchNotFoundException.class)
                        .hasMessage("Branch not found: " + created.id()))
                .verify();
    }

    @Test
    void deleteDeactivatesBranchWithoutRemovingRowAndStampsUpdatedAt() {
        Branch created = create("SUC-001", "Lima Centro");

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
    void deleteFailsForMissingBranch() {
        UUID id = UUID.randomUUID();

        StepVerifier.create(adapter.delete(id, DELETED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BranchNotFoundException.class)
                        .hasMessage("Branch not found: " + id))
                .verify();
    }

    private Branch create(String code, String name) {
        return adapter.create(code, name, null, CREATED_AT).block();
    }
}
