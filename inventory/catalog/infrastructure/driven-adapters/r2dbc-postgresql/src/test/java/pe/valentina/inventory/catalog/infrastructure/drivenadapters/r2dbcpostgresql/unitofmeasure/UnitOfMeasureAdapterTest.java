package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.unitofmeasure;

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
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions.DuplicateUnitOfMeasureCodeException;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureNotFoundException;
import reactor.test.StepVerifier;

@SpringBootTest
@Testcontainers
class UnitOfMeasureAdapterTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00.123456Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-10T08:15:00.654321Z");
    private static final Instant DELETED_AT = Instant.parse("2026-12-17T15:30:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private UnitOfMeasureAdapter adapter;

    @Autowired
    private UnitOfMeasureEntityRepository repository;

    @BeforeEach
    void cleanTable() {
        repository.deleteAll().block();
    }

    @Test
    void createGeneratesIdAndPersistsAsActiveWithAuditDates() {
        StepVerifier.create(adapter.create("KG", "Kilogramo", CREATED_AT))
                .assertNext(created -> {
                    assertThat(created.id()).isNotNull();
                    assertThat(created.id().version()).isEqualTo(4);
                    assertThat(created.code()).isEqualTo("KG");
                    assertThat(created.name()).isEqualTo("Kilogramo");
                    assertThat(created.createdAt()).isEqualTo(CREATED_AT);
                    assertThat(created.updatedAt()).isEqualTo(CREATED_AT);
                })
                .verifyComplete();

        StepVerifier.create(repository.findAll())
                .assertNext(entity -> {
                    assertThat(entity.active()).isTrue();
                    assertThat(entity.createdAt()).isEqualTo(CREATED_AT);
                    assertThat(entity.updatedAt()).isEqualTo(CREATED_AT);
                })
                .verifyComplete();
    }

    @Test
    void createAllowsCodeOfDeactivatedUnit() {
        UnitOfMeasure deactivated = adapter.create("KG", "Kilogramo", CREATED_AT).block();
        adapter.delete(deactivated.id(), DELETED_AT).block();

        StepVerifier.create(adapter.create("KG", "Kilogramo", CREATED_AT))
                .assertNext(created -> assertThat(created.id()).isNotEqualTo(deactivated.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsDuplicateActiveCode() {
        adapter.create("KG", "Kilogramo", CREATED_AT).block();

        StepVerifier.create(adapter.create("KG", "Otro", CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateUnitOfMeasureCodeException.class)
                        .hasMessage("Unit of measure code already exists: KG"))
                .verify();
    }

    @Test
    void findByIdReturnsActiveUnit() {
        UnitOfMeasure created = adapter.create("UND", "Unidad", CREATED_AT).block();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findByIdIgnoresMissingUnit() {
        StepVerifier.create(adapter.findById(UUID.randomUUID()))
                .verifyComplete();
    }

    @Test
    void findByCodeReturnsActiveUnit() {
        UnitOfMeasure created = adapter.create("BOX", "Caja", CREATED_AT).block();

        StepVerifier.create(adapter.findByCode("BOX"))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findAllReturnsOnlyActiveUnits() {
        UnitOfMeasure kg = adapter.create("KG", "Kilogramo", CREATED_AT).block();
        UnitOfMeasure und = adapter.create("UND", "Unidad", CREATED_AT).block();
        adapter.delete(und.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findAll())
                .expectNext(kg)
                .verifyComplete();
    }

    @Test
    void updateChangesCodeAndNameKeepingCreatedAt() {
        UnitOfMeasure created = adapter.create("KG", "Kilo", CREATED_AT).block();
        UnitOfMeasure expected = new UnitOfMeasure(created.id(), "KGM", "Kilogramo", CREATED_AT, UPDATED_AT);

        StepVerifier.create(adapter.update(new UnitOfMeasure(created.id(), "KGM", "Kilogramo", null, UPDATED_AT)))
                .expectNext(expected)
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(expected)
                .verifyComplete();
    }

    @Test
    void updateRejectsDuplicateActiveCode() {
        adapter.create("KG", "Kilogramo", CREATED_AT).block();
        UnitOfMeasure und = adapter.create("UND", "Unidad", CREATED_AT).block();

        StepVerifier.create(adapter.update(new UnitOfMeasure(und.id(), "KG", "Unidad", null, UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateUnitOfMeasureCodeException.class)
                        .hasMessage("Unit of measure code already exists: KG"))
                .verify();
    }

    @Test
    void updateFailsForInactiveUnit() {
        UnitOfMeasure created = adapter.create("KG", "Kilogramo", CREATED_AT).block();
        adapter.delete(created.id(), DELETED_AT).block();

        StepVerifier.create(adapter.update(new UnitOfMeasure(created.id(), "KGM", "Kilogramo", null, UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(UnitOfMeasureNotFoundException.class)
                        .hasMessage("Unit of measure not found: " + created.id()))
                .verify();
    }

    @Test
    void deleteDeactivatesUnitWithoutRemovingRowAndStampsUpdatedAt() {
        UnitOfMeasure created = adapter.create("KG", "Kilogramo", CREATED_AT).block();

        StepVerifier.create(adapter.delete(created.id(), DELETED_AT))
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .verifyComplete();
        StepVerifier.create(adapter.findByCode("KG"))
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
    void deleteFailsForMissingUnit() {
        UUID id = UUID.randomUUID();

        StepVerifier.create(adapter.delete(id, DELETED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(UnitOfMeasureNotFoundException.class)
                        .hasMessage("Unit of measure not found: " + id))
                .verify();
    }
}
