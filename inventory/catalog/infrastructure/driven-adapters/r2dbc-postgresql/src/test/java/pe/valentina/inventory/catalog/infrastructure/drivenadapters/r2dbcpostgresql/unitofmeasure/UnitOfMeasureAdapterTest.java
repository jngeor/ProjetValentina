package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.unitofmeasure;

import static org.assertj.core.api.Assertions.assertThat;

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
    void createGeneratesIdAndPersistsAsActive() {
        StepVerifier.create(adapter.create("KG", "Kilogramo"))
                .assertNext(created -> {
                    assertThat(created.id()).isNotNull();
                    assertThat(created.id().version()).isEqualTo(4);
                    assertThat(created.code()).isEqualTo("KG");
                    assertThat(created.name()).isEqualTo("Kilogramo");
                })
                .verifyComplete();

        StepVerifier.create(repository.findAll())
                .assertNext(entity -> assertThat(entity.active()).isTrue())
                .verifyComplete();
    }

    @Test
    void createAllowsCodeOfDeactivatedUnit() {
        UnitOfMeasure deactivated = adapter.create("KG", "Kilogramo").block();
        adapter.delete(deactivated.id()).block();

        StepVerifier.create(adapter.create("KG", "Kilogramo"))
                .assertNext(created -> assertThat(created.id()).isNotEqualTo(deactivated.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsDuplicateActiveCode() {
        adapter.create("KG", "Kilogramo").block();

        StepVerifier.create(adapter.create("KG", "Otro"))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateUnitOfMeasureCodeException.class)
                        .hasMessage("Unit of measure code already exists: KG"))
                .verify();
    }

    @Test
    void findByIdReturnsActiveUnit() {
        UnitOfMeasure created = adapter.create("UND", "Unidad").block();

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
        UnitOfMeasure created = adapter.create("BOX", "Caja").block();

        StepVerifier.create(adapter.findByCode("BOX"))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findAllReturnsOnlyActiveUnits() {
        UnitOfMeasure kg = adapter.create("KG", "Kilogramo").block();
        UnitOfMeasure und = adapter.create("UND", "Unidad").block();
        adapter.delete(und.id()).block();

        StepVerifier.create(adapter.findAll())
                .expectNext(kg)
                .verifyComplete();
    }

    @Test
    void updateChangesCodeAndName() {
        UnitOfMeasure created = adapter.create("KG", "Kilo").block();
        UnitOfMeasure changed = new UnitOfMeasure(created.id(), "KGM", "Kilogramo");

        StepVerifier.create(adapter.update(changed))
                .expectNext(changed)
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(changed)
                .verifyComplete();
    }

    @Test
    void updateRejectsDuplicateActiveCode() {
        adapter.create("KG", "Kilogramo").block();
        UnitOfMeasure und = adapter.create("UND", "Unidad").block();

        StepVerifier.create(adapter.update(new UnitOfMeasure(und.id(), "KG", "Unidad")))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateUnitOfMeasureCodeException.class)
                        .hasMessage("Unit of measure code already exists: KG"))
                .verify();
    }

    @Test
    void updateFailsForInactiveUnit() {
        UnitOfMeasure created = adapter.create("KG", "Kilogramo").block();
        adapter.delete(created.id()).block();

        StepVerifier.create(adapter.update(new UnitOfMeasure(created.id(), "KGM", "Kilogramo")))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(UnitOfMeasureNotFoundException.class)
                        .hasMessage("Unit of measure not found: " + created.id()))
                .verify();
    }

    @Test
    void deleteDeactivatesUnitWithoutRemovingRow() {
        UnitOfMeasure created = adapter.create("KG", "Kilogramo").block();

        StepVerifier.create(adapter.delete(created.id()))
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .verifyComplete();
        StepVerifier.create(adapter.findByCode("KG"))
                .verifyComplete();
        StepVerifier.create(repository.findById(created.id()))
                .assertNext(entity -> assertThat(entity.active()).isFalse())
                .verifyComplete();
    }

    @Test
    void deleteFailsForMissingUnit() {
        UUID id = UUID.randomUUID();

        StepVerifier.create(adapter.delete(id))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(UnitOfMeasureNotFoundException.class)
                        .hasMessage("Unit of measure not found: " + id))
                .verify();
    }
}
