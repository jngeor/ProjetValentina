package pe.valentina.inventory.catalog;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Starts the whole application against a real PostgreSQL and calls the API end to end,
 * to check the wiring between modules, the configuration and the migrations (ADR 0014).
 * The container data is passed through the same CATALOG_DB_* variables that application.yaml reads.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class AppServiceApplicationTest {

    private static final String BASE = "/api/v1/units-of-measure";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @DynamicPropertySource
    static void databaseVariables(DynamicPropertyRegistry registry) {
        registry.add("CATALOG_DB_HOST", POSTGRES::getHost);
        registry.add("CATALOG_DB_PORT", () -> POSTGRES.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT));
        registry.add("CATALOG_DB_NAME", POSTGRES::getDatabaseName);
        registry.add("CATALOG_DB_USERNAME", POSTGRES::getUsername);
        registry.add("CATALOG_DB_PASSWORD", POSTGRES::getPassword);
    }

    @LocalServerPort
    private int port;

    @Test
    void createsAndFindsUnitOfMeasureEndToEnd() {
        WebTestClient client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        byte[] created = client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "KG", "name", "Kilogramo"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .returnResult()
                .getResponseBodyContent();
        String id = JsonPath.read(new String(created, StandardCharsets.UTF_8), "$.data.id");

        client.get().uri(BASE + "/{id}", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data.id").isEqualTo(id)
                .jsonPath("$.data.code").isEqualTo("KG")
                .jsonPath("$.data.name").isEqualTo("Kilogramo");
    }
}
