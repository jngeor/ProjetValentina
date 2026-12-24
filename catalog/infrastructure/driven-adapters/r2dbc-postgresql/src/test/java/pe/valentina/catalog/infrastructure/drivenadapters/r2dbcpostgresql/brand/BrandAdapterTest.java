package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.brand;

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
import pe.valentina.catalog.domain.model.brand.Brand;
import pe.valentina.catalog.domain.model.brand.exceptions.BrandNotFoundException;
import pe.valentina.catalog.domain.model.brand.exceptions.DuplicateBrandNameException;
import reactor.test.StepVerifier;

@SpringBootTest
@Testcontainers
class BrandAdapterTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00.123456Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-10T08:15:00.654321Z");
    private static final Instant DELETED_AT = Instant.parse("2026-12-24T15:30:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private BrandAdapter adapter;

    @Autowired
    private BrandEntityRepository repository;

    @BeforeEach
    void cleanTable() {
        repository.deleteAll().block();
    }

    @Test
    void createGeneratesIdAndPersistsAsActiveWithAuditDates() {
        StepVerifier.create(adapter.create("Costeño", CREATED_AT))
                .assertNext(created -> {
                    assertThat(created.id()).isNotNull();
                    assertThat(created.id().version()).isEqualTo(4);
                    assertThat(created.name()).isEqualTo("Costeño");
                    assertThat(created.createdAt()).isEqualTo(CREATED_AT);
                    assertThat(created.updatedAt()).isEqualTo(CREATED_AT);
                })
                .verifyComplete();

        StepVerifier.create(repository.findAll())
                .assertNext(entity -> assertThat(entity.active()).isTrue())
                .verifyComplete();
    }

    @Test
    void createAllowsNameOfDeactivatedBrand() {
        Brand deactivated = adapter.create("Costeño", CREATED_AT).block();
        adapter.delete(deactivated.id(), DELETED_AT).block();

        StepVerifier.create(adapter.create("Costeño", CREATED_AT))
                .assertNext(created -> assertThat(created.id()).isNotEqualTo(deactivated.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsDuplicateActiveNameIgnoringCase() {
        adapter.create("Costeño", CREATED_AT).block();

        StepVerifier.create(adapter.create("COSTEÑO", CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateBrandNameException.class)
                        .hasMessage("Brand name already exists: COSTEÑO"))
                .verify();
    }

    @Test
    void findByIdReturnsActiveBrand() {
        Brand created = adapter.create("Paisana", CREATED_AT).block();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findByIdIgnoresMissingBrand() {
        StepVerifier.create(adapter.findById(UUID.randomUUID()))
                .verifyComplete();
    }

    @Test
    void findAllReturnsOnlyActiveBrands() {
        Brand costeno = adapter.create("Costeño", CREATED_AT).block();
        Brand paisana = adapter.create("Paisana", CREATED_AT).block();
        adapter.delete(paisana.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findAll())
                .expectNext(costeno)
                .verifyComplete();
    }

    @Test
    void updateChangesNameKeepingCreatedAt() {
        Brand created = adapter.create("Costeno", CREATED_AT).block();
        Brand expected = new Brand(created.id(), "Costeño", CREATED_AT, UPDATED_AT);

        StepVerifier.create(adapter.update(new Brand(created.id(), "Costeño", null, UPDATED_AT)))
                .expectNext(expected)
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(expected)
                .verifyComplete();
    }

    @Test
    void updateRejectsDuplicateActiveNameIgnoringCase() {
        adapter.create("Costeño", CREATED_AT).block();
        Brand paisana = adapter.create("Paisana", CREATED_AT).block();

        StepVerifier.create(adapter.update(new Brand(paisana.id(), "costeño", null, UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateBrandNameException.class)
                        .hasMessage("Brand name already exists: costeño"))
                .verify();
    }

    @Test
    void updateFailsForInactiveBrand() {
        Brand created = adapter.create("Costeño", CREATED_AT).block();
        adapter.delete(created.id(), DELETED_AT).block();

        StepVerifier.create(adapter.update(new Brand(created.id(), "Otra", null, UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BrandNotFoundException.class)
                        .hasMessage("Brand not found: " + created.id()))
                .verify();
    }

    @Test
    void deleteDeactivatesBrandWithoutRemovingRowAndStampsUpdatedAt() {
        Brand created = adapter.create("Costeño", CREATED_AT).block();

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
    void deleteFailsForMissingBrand() {
        UUID id = UUID.randomUUID();

        StepVerifier.create(adapter.delete(id, DELETED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BrandNotFoundException.class)
                        .hasMessage("Brand not found: " + id))
                .verify();
    }
}
