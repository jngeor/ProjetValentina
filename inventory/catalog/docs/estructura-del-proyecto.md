# Estructura del proyecto catalog

Este documento describe cómo está organizado `catalog` y cómo agregar una nueva entidad de la base de datos
siguiendo la misma estructura. `UnitOfMeasure` es el ejemplo de referencia: cada paso apunta a sus clases.

Las decisiones y sus motivos están en los ADRs de [`docs/adr/`](adr/).

## Módulos

```
inventory/catalog/
├── pom.xml                                  pom padre (Spring Boot, Reactor, Lombok, JaCoCo)
├── lombok.config
├── domain/
│   ├── model/                               records + interfaces (gateways) + excepciones
│   └── usecase/                             casos de uso
├── infrastructure/
│   ├── driven-adapters/
│   │   └── r2dbc-postgresql/                persistencia (implementa los gateways)
│   └── entry-points/
│       └── reactive-web/                    API REST (handlers + RouterRest)
├── applications/
│   └── app-service/                         aplicación ejecutable y configuración
├── deployment/
└── docs/
```

| Módulo             | Responsabilidad                                         | Depende de          | ADR        |
|--------------------|---------------------------------------------------------|---------------------|------------|
| `model`            | Records, gateways y excepciones del dominio             | —                   | 0002, 0003, 0012 |
| `usecase`          | Casos de uso; Java puro, sin Spring                     | `model`             | 0010       |
| `r2dbc-postgresql` | Implementa los gateways con Spring Data R2DBC + Flyway  | `model`             | 0006       |
| `reactive-web`     | Expone los casos de uso por HTTP                        | `usecase`           | 0011       |
| `app-service`      | Arranca la aplicación, configura y registra los beans   | todos los anteriores| 0005, 0010 |

Todos los módulos heredan del pom padre `reactor-core` y Lombok.

## Convenciones

- **Paquetes**: `pe.valentina.inventory.catalog` + ruta del módulo, en minúsculas y sin guiones,
  con **un subpaquete por entidad** en cada módulo (ADR 0001).
- **Reactivo de punta a punta**: `Mono` / `Flux` (ADR 0003).
- **Borrado lógico siempre**: columna `active`, no expuesta en el dominio (ADR 0006).
- **Logs** solo en los adaptadores (ADR 0009).
- **Respuesta estándar** `ApiResponse` (`code`, `type`, `data`) en todos los endpoints (ADR 0011).
- **Cobertura** ≥ 90% de líneas y ramas por módulo; las exclusiones se deciden en conjunto (ADR 0007).

## Agregar una nueva entidad

Los pasos usan `<Entidad>` (por ejemplo `Product`) y `<entidad>` para el subpaquete (por ejemplo `product`).
Las rutas de paquete se abrevian con `...` a partir de `pe.valentina.inventory.catalog`.

### 1. Dominio: `domain/model`

| Crear                                                        | Ejemplo                                              |
|--------------------------------------------------------------|------------------------------------------------------|
| Record `...domain.model.<entidad>.<Entidad>`                 | `UnitOfMeasure`                                      |
| Gateway `...domain.model.<entidad>.gateways.<Entidad>Repository` | `UnitOfMeasureRepository`                        |
| Excepción `...domain.model.<entidad>.exceptions.<Entidad>NotFoundException` | `UnitOfMeasureNotFoundException`  |
| Excepción `...domain.model.<entidad>.exceptions.Duplicate<Entidad><Campo>Exception`, una por campo único | `DuplicateUnitOfMeasureCodeException` |

- El record no tiene validaciones ni lógica, ni la columna `active`.
- Los campos (tipo, columna, obligatorio, largo máximo, único) se definen en el ADR de la entidad, como en el ADR 0004.
- El `id` es `UUID` v4 y lo genera la implementación de `create`.
- Las excepciones extienden `NotFoundException` o `DuplicateException` de `...domain.model.exceptions`
  y llevan un mensaje en inglés con el dato que falló (ADR 0012).
- Si falta el registro, las búsquedas devuelven `Mono` vacío; `update` y `delete` terminan con
  `<Entidad>NotFoundException` (ADR 0004, 0012).
- Sin tests: el módulo está excluido de la cobertura.

### 2. Persistencia: `infrastructure/driven-adapters/r2dbc-postgresql`

| Crear                                                                          | Ejemplo                              |
|--------------------------------------------------------------------------------|--------------------------------------|
| Migración `src/main/resources/db/migration/V<n>__create_<tabla>.sql`           | `V1__create_unit_of_measure.sql`     |
| Record de paquete `...r2dbcpostgresql.<entidad>.<Entidad>Entity`               | `UnitOfMeasureEntity`                |
| Interfaz de paquete `...r2dbcpostgresql.<entidad>.<Entidad>EntityRepository`   | `UnitOfMeasureEntityRepository`      |
| Clase pública `...r2dbcpostgresql.<entidad>.<Entidad>Adapter`                  | `UnitOfMeasureAdapter`               |
| Test de integración `<Entidad>AdapterTest`                                     | `UnitOfMeasureAdapterTest`           |

- La tabla incluye `active BOOLEAN NOT NULL DEFAULT TRUE`.
- Cada campo único de negocio lleva un **índice único parcial** `... WHERE active`.
- `V<n>` es el siguiente número libre; las migraciones ya aplicadas no se modifican.
- El repositorio solo consulta registros activos (`...AndActiveTrue`) y tiene un `deactivate` con `@Modifying`.
- El adaptador:
  - crea con `R2dbcEntityTemplate.insert` (el `id` se genera antes de guardar);
  - loguea `INFO` al crear, actualizar y borrar, `DEBUG` en las lecturas y `WARN` si no existe al actualizar o borrar;
  - emite `<Entidad>NotFoundException` si no existe al actualizar o borrar, y traduce
    `DataIntegrityViolationException` a `Duplicate<Entidad><Campo>Exception`.
- El test usa Testcontainers (`postgres:18-alpine`); requiere Docker.

### 3. Caso de uso: `domain/usecase`

| Crear                                                      | Ejemplo                    |
|------------------------------------------------------------|----------------------------|
| Clase `...domain.usecase.<entidad>.<Entidad>UseCase`       | `UnitOfMeasureUseCase`     |
| Test unitario `<Entidad>UseCaseTest` (Mockito, sin Spring) | `UnitOfMeasureUseCaseTest` |

- Clase concreta con `@RequiredArgsConstructor`; recibe el gateway por constructor.
- Sin logs. Las reglas de negocio se agregan decidiéndolas una por una.

### 4. Registro del bean: `applications/app-service`

- Agregar un método `@Bean` para `<Entidad>UseCase` en `...config.UseCaseConfig`.

### 5. API: `infrastructure/entry-points/reactive-web`

| Crear                                                                       | Ejemplo                       |
|-----------------------------------------------------------------------------|-------------------------------|
| DTO de entrada `...reactiveweb.<entidad>.dto.<Entidad>Request`              | `UnitOfMeasureRequest`        |
| DTO de salida `...reactiveweb.<entidad>.dto.<Entidad>Response`              | `UnitOfMeasureResponse`       |
| Handler `...reactiveweb.<entidad>.<Entidad>Handler`                         | `UnitOfMeasureHandler`        |
| Rutas en `...reactiveweb.RouterRest`                                        | `/api/v1/units-of-measure`    |
| Test `<Entidad>RouterTest` (`WebTestClient` sobre `RouterRest`)             | `UnitOfMeasureRouterTest`     |

- DTOs con `@Data @Builder @NoArgsConstructor @AllArgsConstructor`.
- Un solo DTO de entrada para crear y actualizar, con Bean Validation y mensajes explícitos en inglés.
  Los límites coinciden con las columnas de la tabla.
- Ruta base `/api/v1/<entidades-en-plural-con-guiones>`, con las mismas operaciones y códigos que UnitOfMeasure.
- Todas las respuestas se arman con `Responses` (`ApiResponse`); las excepciones del dominio y los errores
  no previstos los traduce `ErrorHandler`, que no se modifica al agregar una entidad.

### 6. Documentación y verificación

- Si la entidad requiere una decisión nueva (por ejemplo, conversiones o reglas de negocio), se registra en un ADR nuevo.
- `./mvnw verify` desde `inventory/catalog` debe pasar con la cobertura cumplida en todos los módulos.
  Incluye `AppServiceApplicationTest`, que levanta la aplicación completa (ADR 0014).

## Ejecutar

```bash
# Build completo con tests y cobertura (requiere Docker para los tests de r2dbc-postgresql y app-service)
./mvnw verify

# Ejecutar la aplicación (puerto 8080)
CATALOG_DB_HOST=... CATALOG_DB_PORT=... CATALOG_DB_NAME=... \
CATALOG_DB_USERNAME=... CATALOG_DB_PASSWORD=... \
java -jar applications/app-service/target/app-service-0.0.1-SNAPSHOT.jar
```

- Los logs salen en JSON (formato logstash). Para ver los `DEBUG`: `LOGGING_LEVEL_PE_VALENTINA=DEBUG`.
- El reporte de cobertura de cada módulo queda en `<módulo>/target/site/jacoco/index.html`.
