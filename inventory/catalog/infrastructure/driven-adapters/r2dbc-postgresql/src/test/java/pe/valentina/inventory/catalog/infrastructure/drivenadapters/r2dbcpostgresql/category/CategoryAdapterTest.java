package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.category;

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
import pe.valentina.inventory.catalog.domain.model.category.Category;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.DuplicateCategoryNameException;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.ParentCategoryNotFoundException;
import reactor.test.StepVerifier;

@SpringBootTest
@Testcontainers
class CategoryAdapterTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00.123456Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-10T08:15:00.654321Z");
    private static final Instant DELETED_AT = Instant.parse("2026-12-17T15:30:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private CategoryAdapter adapter;

    @Autowired
    private CategoryEntityRepository repository;

    @Autowired
    private R2dbcEntityTemplate template;

    @BeforeEach
    void cleanTable() {
        template.delete(CategoryEntity.class).all().block();
    }

    @Test
    void createGeneratesIdAndPersistsAsActiveWithAuditDates() {
        StepVerifier.create(adapter.create("Ropa", "Prendas de vestir", null, CREATED_AT))
                .assertNext(created -> {
                    assertThat(created.id()).isNotNull();
                    assertThat(created.id().version()).isEqualTo(4);
                    assertThat(created.name()).isEqualTo("Ropa");
                    assertThat(created.description()).isEqualTo("Prendas de vestir");
                    assertThat(created.parentCategoryId()).isNull();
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
    void createPersistsParentAndOptionalDescription() {
        Category parent = adapter.create("Ropa", null, null, CREATED_AT).block();

        StepVerifier.create(adapter.create("Camisas", null, parent.id(), CREATED_AT))
                .assertNext(created -> {
                    assertThat(created.description()).isNull();
                    assertThat(created.parentCategoryId()).isEqualTo(parent.id());
                })
                .verifyComplete();
    }

    @Test
    void createRejectsDuplicateRootNameIgnoringCase() {
        adapter.create("Ropa", null, null, CREATED_AT).block();

        StepVerifier.create(adapter.create("ROPA", null, null, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateCategoryNameException.class)
                        .hasMessage("Category name already exists under the same parent: ROPA"))
                .verify();
    }

    @Test
    void createRejectsDuplicateNameUnderSameParent() {
        Category parent = adapter.create("Ropa", null, null, CREATED_AT).block();
        adapter.create("Accesorios", null, parent.id(), CREATED_AT).block();

        StepVerifier.create(adapter.create("accesorios", null, parent.id(), CREATED_AT))
                .expectError(DuplicateCategoryNameException.class)
                .verify();
    }

    @Test
    void createAllowsSameNameUnderDifferentParents() {
        Category ropa = adapter.create("Ropa", null, null, CREATED_AT).block();
        Category electronica = adapter.create("Electrónica", null, null, CREATED_AT).block();
        adapter.create("Accesorios", null, ropa.id(), CREATED_AT).block();

        StepVerifier.create(adapter.create("Accesorios", null, electronica.id(), CREATED_AT))
                .assertNext(created -> assertThat(created.parentCategoryId()).isEqualTo(electronica.id()))
                .verifyComplete();
    }

    @Test
    void createAllowsNameOfDeactivatedCategory() {
        Category deactivated = adapter.create("Ropa", null, null, CREATED_AT).block();
        adapter.delete(deactivated.id(), DELETED_AT).block();

        StepVerifier.create(adapter.create("Ropa", null, null, CREATED_AT))
                .assertNext(created -> assertThat(created.id()).isNotEqualTo(deactivated.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsMissingParent() {
        UUID parentId = UUID.randomUUID();

        StepVerifier.create(adapter.create("Camisas", null, parentId, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ParentCategoryNotFoundException.class)
                        .hasMessage("Parent category not found: " + parentId))
                .verify();
    }

    @Test
    void findByIdReturnsActiveCategory() {
        Category created = adapter.create("Ropa", "Prendas", null, CREATED_AT).block();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findByIdIgnoresMissingCategory() {
        StepVerifier.create(adapter.findById(UUID.randomUUID()))
                .verifyComplete();
    }

    @Test
    void findAllReturnsOnlyActiveCategories() {
        Category ropa = adapter.create("Ropa", null, null, CREATED_AT).block();
        Category hogar = adapter.create("Hogar", null, null, CREATED_AT).block();
        adapter.delete(hogar.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findAll())
                .expectNext(ropa)
                .verifyComplete();
    }

    @Test
    void findChildrenReturnsOnlyActiveDirectChildren() {
        Category ropa = adapter.create("Ropa", null, null, CREATED_AT).block();
        Category camisas = adapter.create("Camisas", null, ropa.id(), CREATED_AT).block();
        Category pantalones = adapter.create("Pantalones", null, ropa.id(), CREATED_AT).block();
        adapter.create("Manga corta", null, camisas.id(), CREATED_AT).block();
        adapter.delete(pantalones.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findChildren(ropa.id()))
                .expectNext(camisas)
                .verifyComplete();
    }

    @Test
    void updateChangesNameDescriptionAndParentKeepingCreatedAt() {
        Category ropa = adapter.create("Ropa", null, null, CREATED_AT).block();
        Category created = adapter.create("Camisa", null, null, CREATED_AT).block();
        Category changed = new Category(created.id(), "Camisas", "Todas las camisas", ropa.id(), null, UPDATED_AT);
        Category expected = new Category(created.id(), "Camisas", "Todas las camisas", ropa.id(), CREATED_AT,
                UPDATED_AT);

        StepVerifier.create(adapter.update(changed))
                .expectNext(expected)
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(expected)
                .verifyComplete();
    }

    @Test
    void updateRejectsDuplicateNameUnderSameParent() {
        adapter.create("Ropa", null, null, CREATED_AT).block();
        Category hogar = adapter.create("Hogar", null, null, CREATED_AT).block();

        StepVerifier.create(adapter.update(new Category(hogar.id(), "ropa", null, null, null, UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateCategoryNameException.class)
                        .hasMessage("Category name already exists under the same parent: ropa"))
                .verify();
    }

    @Test
    void updateRejectsMissingParent() {
        Category created = adapter.create("Ropa", null, null, CREATED_AT).block();
        UUID parentId = UUID.randomUUID();

        StepVerifier.create(adapter.update(new Category(created.id(), "Ropa", null, parentId, null, UPDATED_AT)))
                .expectError(ParentCategoryNotFoundException.class)
                .verify();
    }

    @Test
    void updateFailsForInactiveCategory() {
        Category created = adapter.create("Ropa", null, null, CREATED_AT).block();
        adapter.delete(created.id(), DELETED_AT).block();

        StepVerifier.create(adapter.update(new Category(created.id(), "Ropa", null, null, null, UPDATED_AT)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryNotFoundException.class)
                        .hasMessage("Category not found: " + created.id()))
                .verify();
    }

    @Test
    void deleteDeactivatesCategoryWithoutRemovingRowAndStampsUpdatedAt() {
        Category created = adapter.create("Ropa", null, null, CREATED_AT).block();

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
    void deleteFailsForMissingCategory() {
        UUID id = UUID.randomUUID();

        StepVerifier.create(adapter.delete(id, DELETED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryNotFoundException.class)
                        .hasMessage("Category not found: " + id))
                .verify();
    }
}
