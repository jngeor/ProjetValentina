package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.category;

import static org.assertj.core.api.Assertions.assertThat;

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
    void createGeneratesIdAndPersistsAsActive() {
        StepVerifier.create(adapter.create("Ropa", "Prendas de vestir", null))
                .assertNext(created -> {
                    assertThat(created.id()).isNotNull();
                    assertThat(created.id().version()).isEqualTo(4);
                    assertThat(created.name()).isEqualTo("Ropa");
                    assertThat(created.description()).isEqualTo("Prendas de vestir");
                    assertThat(created.parentCategoryId()).isNull();
                })
                .verifyComplete();

        StepVerifier.create(repository.findAll())
                .assertNext(entity -> assertThat(entity.active()).isTrue())
                .verifyComplete();
    }

    @Test
    void createPersistsParentAndOptionalDescription() {
        Category parent = adapter.create("Ropa", null, null).block();

        StepVerifier.create(adapter.create("Camisas", null, parent.id()))
                .assertNext(created -> {
                    assertThat(created.description()).isNull();
                    assertThat(created.parentCategoryId()).isEqualTo(parent.id());
                })
                .verifyComplete();
    }

    @Test
    void createRejectsDuplicateRootNameIgnoringCase() {
        adapter.create("Ropa", null, null).block();

        StepVerifier.create(adapter.create("ROPA", null, null))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateCategoryNameException.class)
                        .hasMessage("Category name already exists under the same parent: ROPA"))
                .verify();
    }

    @Test
    void createRejectsDuplicateNameUnderSameParent() {
        Category parent = adapter.create("Ropa", null, null).block();
        adapter.create("Accesorios", null, parent.id()).block();

        StepVerifier.create(adapter.create("accesorios", null, parent.id()))
                .expectError(DuplicateCategoryNameException.class)
                .verify();
    }

    @Test
    void createAllowsSameNameUnderDifferentParents() {
        Category ropa = adapter.create("Ropa", null, null).block();
        Category electronica = adapter.create("Electrónica", null, null).block();
        adapter.create("Accesorios", null, ropa.id()).block();

        StepVerifier.create(adapter.create("Accesorios", null, electronica.id()))
                .assertNext(created -> assertThat(created.parentCategoryId()).isEqualTo(electronica.id()))
                .verifyComplete();
    }

    @Test
    void createAllowsNameOfDeactivatedCategory() {
        Category deactivated = adapter.create("Ropa", null, null).block();
        adapter.delete(deactivated.id()).block();

        StepVerifier.create(adapter.create("Ropa", null, null))
                .assertNext(created -> assertThat(created.id()).isNotEqualTo(deactivated.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsMissingParent() {
        UUID parentId = UUID.randomUUID();

        StepVerifier.create(adapter.create("Camisas", null, parentId))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ParentCategoryNotFoundException.class)
                        .hasMessage("Parent category not found: " + parentId))
                .verify();
    }

    @Test
    void findByIdReturnsActiveCategory() {
        Category created = adapter.create("Ropa", "Prendas", null).block();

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
        Category ropa = adapter.create("Ropa", null, null).block();
        Category hogar = adapter.create("Hogar", null, null).block();
        adapter.delete(hogar.id()).block();

        StepVerifier.create(adapter.findAll())
                .expectNext(ropa)
                .verifyComplete();
    }

    @Test
    void findChildrenReturnsOnlyActiveDirectChildren() {
        Category ropa = adapter.create("Ropa", null, null).block();
        Category camisas = adapter.create("Camisas", null, ropa.id()).block();
        Category pantalones = adapter.create("Pantalones", null, ropa.id()).block();
        adapter.create("Manga corta", null, camisas.id()).block();
        adapter.delete(pantalones.id()).block();

        StepVerifier.create(adapter.findChildren(ropa.id()))
                .expectNext(camisas)
                .verifyComplete();
    }

    @Test
    void updateChangesNameDescriptionAndParent() {
        Category ropa = adapter.create("Ropa", null, null).block();
        Category created = adapter.create("Camisa", null, null).block();
        Category changed = new Category(created.id(), "Camisas", "Todas las camisas", ropa.id());

        StepVerifier.create(adapter.update(changed))
                .expectNext(changed)
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(changed)
                .verifyComplete();
    }

    @Test
    void updateRejectsDuplicateNameUnderSameParent() {
        adapter.create("Ropa", null, null).block();
        Category hogar = adapter.create("Hogar", null, null).block();

        StepVerifier.create(adapter.update(new Category(hogar.id(), "ropa", null, null)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateCategoryNameException.class)
                        .hasMessage("Category name already exists under the same parent: ropa"))
                .verify();
    }

    @Test
    void updateRejectsMissingParent() {
        Category created = adapter.create("Ropa", null, null).block();
        UUID parentId = UUID.randomUUID();

        StepVerifier.create(adapter.update(new Category(created.id(), "Ropa", null, parentId)))
                .expectError(ParentCategoryNotFoundException.class)
                .verify();
    }

    @Test
    void updateFailsForInactiveCategory() {
        Category created = adapter.create("Ropa", null, null).block();
        adapter.delete(created.id()).block();

        StepVerifier.create(adapter.update(new Category(created.id(), "Ropa", null, null)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryNotFoundException.class)
                        .hasMessage("Category not found: " + created.id()))
                .verify();
    }

    @Test
    void deleteDeactivatesCategoryWithoutRemovingRow() {
        Category created = adapter.create("Ropa", null, null).block();

        StepVerifier.create(adapter.delete(created.id()))
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .verifyComplete();
        StepVerifier.create(repository.findById(created.id()))
                .assertNext(entity -> assertThat(entity.active()).isFalse())
                .verifyComplete();
    }

    @Test
    void deleteFailsForMissingCategory() {
        UUID id = UUID.randomUUID();

        StepVerifier.create(adapter.delete(id))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryNotFoundException.class)
                        .hasMessage("Category not found: " + id))
                .verify();
    }
}
