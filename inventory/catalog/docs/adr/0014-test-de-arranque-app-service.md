# 0014. Test de arranque de app-service

- Estado: Aceptada
- Fecha: 2026-12-09

## Contexto

Los tests de cada módulo prueban su capa por separado: el caso de uso con el gateway simulado, el adaptador
contra PostgreSQL y la API con el caso de uso simulado. Nada comprobaba que `app-service` arma bien la
aplicación completa: beans de `UseCaseConfig`, conexión entre módulos, `application.yaml` y migraciones.
Un error en esa unión dejaba `verify` en verde y solo aparecía al ejecutar la aplicación.

## Decisión

- Test `AppServiceApplicationTest` en `applications/app-service`, paquete `pe.valentina.inventory.catalog`.
- `@SpringBootTest` con `RANDOM_PORT`: levanta la aplicación completa en un puerto aleatorio.
- PostgreSQL con Testcontainers (`postgres:18-alpine`), igual que en `r2dbc-postgresql` (ver ADR 0006).
- La conexión se entrega con `@DynamicPropertySource` a través de las **mismas variables `CATALOG_DB_*`**
  que lee `application.yaml` (ver ADR 0005), y no con `@ServiceConnection`. Así el test también prueba
  que el archivo arma bien las URLs de R2DBC y de Flyway.
- Hace una llamada HTTP real de punta a punta con `WebTestClient`: `POST /api/v1/units-of-measure`
  y luego `GET` por id.
- Dependencias de test en `app-service`: `spring-boot-starter-test`, `testcontainers-postgresql`
  y `testcontainers-junit-jupiter`.

## Consecuencias

- `verify` falla si la aplicación no arranca o si la unión entre módulos está rota.
- `app-service` sigue excluido de la cobertura (ver ADR 0007); el test verifica el arranque, no mide cobertura.
- Los tests de `app-service` requieren Docker.
- Por ahora el test solo cubre `UnitOfMeasure`. Si debe crecer con cada entidad nueva se decidirá más adelante.
