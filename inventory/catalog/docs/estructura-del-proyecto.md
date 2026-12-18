# Estructura del proyecto catalog

Este documento describe cómo está organizado `catalog` y cómo agregar una nueva entidad de la base de datos
siguiendo la misma estructura. `UnitOfMeasure` es el ejemplo de referencia: cada paso apunta a sus clases.
`Category` es el ejemplo de una entidad con **jerarquía y reglas de negocio**; lo que agrega está en
[Entidades con jerarquía y reglas](#entidades-con-jerarquía-y-reglas).
`Product` es el ejemplo de una entidad que **referencia a otras**; lo que agrega está en
[Entidades que referencian a otras](#entidades-que-referencian-a-otras).
Todas las entidades llevan los campos de auditoría `createdAt` y `updatedAt`; cómo se asignan está en
[Campos de auditoría](#campos-de-auditoría).

| Entidad         | Qué ilustra                                                                        | ADR  |
|-----------------|------------------------------------------------------------------------------------|------|
| `UnitOfMeasure` | CRUD básico (su única regla, no borrar con productos, viene de `Product`)           | 0004 |
| `Category`      | Relación con un padre (llave foránea a sí misma) y reglas en el caso de uso         | 0016 |
| `Product`       | Llaves foráneas a otras entidades, campos inmutables, enum y búsqueda sin mayúsculas | 0017 |

Las decisiones y sus motivos están en los ADRs de [`docs/adr/`](adr/).

## Módulos

```
inventory/catalog/
├── pom.xml                                  pom padre (Spring Boot, Reactor, Lombok, JaCoCo)
├── lombok.config
├── domain/
│   ├── model/                               records + enums + interfaces (gateways) + excepciones
│   └── usecase/                             casos de uso
├── infrastructure/
│   ├── driven-adapters/
│   │   └── r2dbc-postgresql/                persistencia (implementa los gateways)
│   └── entry-points/
│       └── reactive-web/                    API REST (handlers + RouterRest)
├── applications/
│   └── app-service/                         aplicación ejecutable y configuración
├── deployment/
│   ├── Dockerfile                           imagen de la aplicación (ADR 0019)
│   └── local/                               PostgreSQL local (compose) y variables (.env)
├── bruno/                                   colección de Bruno para pruebas de usuario
└── docs/
```

| Módulo             | Responsabilidad                                         | Depende de          | ADR        |
|--------------------|---------------------------------------------------------|---------------------|------------|
| `model`            | Records, enums, gateways y excepciones del dominio      | —                   | 0002, 0003, 0012 |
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
- **Auditoría siempre**: `createdAt` y `updatedAt` (`Instant`, UTC) en el record, la tabla y la respuesta;
  los asigna el caso de uso con un `Clock` (ADR 0018).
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

- El record no tiene validaciones ni lógica, ni la columna `active`. Termina con `Instant createdAt, Instant updatedAt`.
- Los campos (tipo, columna, obligatorio, largo máximo, único) se definen en el ADR de la entidad, como en el ADR 0004.
- El `id` es `UUID` v4 y lo genera la implementación de `create`.
- En el gateway, `create` recibe al final `Instant createdAt` y `delete` recibe `(UUID id, Instant deletedAt)`.
- Las excepciones extienden `NotFoundException` (404), `DuplicateException` (409) o `ConflictException` (409)
  de `...domain.model.exceptions` y llevan un mensaje en inglés con el dato que falló (ADR 0012).
  `ConflictException` es para reglas de negocio que no son duplicados, con nombre `<Entidad><Regla>Exception`.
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

- La tabla incluye `active BOOLEAN NOT NULL DEFAULT TRUE`, `created_at TIMESTAMPTZ NOT NULL` y
  `updated_at TIMESTAMPTZ NOT NULL`, estas dos **sin** `DEFAULT`.
- Cada campo único de negocio lleva un **índice único parcial** `... WHERE active`.
- `V<n>` es el siguiente número libre; las migraciones ya aplicadas no se modifican.
- El repositorio solo consulta registros activos (`...AndActiveTrue`) y tiene un `deactivate(id, updatedAt)` con
  `@Modifying` que también actualiza `updated_at`.
- El adaptador:
  - crea con `R2dbcEntityTemplate.insert` (el `id` se genera antes de guardar), con `createdAt` en ambas fechas;
  - al actualizar conserva el `createdAt` de la fila actual y usa el `updatedAt` del record;
  - loguea `INFO` al crear, actualizar y borrar, `DEBUG` en las lecturas y `WARN` si no existe al actualizar o borrar;
  - emite `<Entidad>NotFoundException` si no existe al actualizar o borrar, y traduce
    `DataIntegrityViolationException` a `Duplicate<Entidad><Campo>Exception`. Si la tabla tiene más
    restricciones (por ejemplo, llaves foráneas), las distingue por el nombre de la restricción, que se
    declara explícitamente en la migración (ver `CategoryAdapter`).
- El test usa Testcontainers (`postgres:18-alpine`); requiere Docker.

### 3. Caso de uso: `domain/usecase`

| Crear                                                      | Ejemplo                    |
|------------------------------------------------------------|----------------------------|
| Clase `...domain.usecase.<entidad>.<Entidad>UseCase`       | `UnitOfMeasureUseCase`     |
| Test unitario `<Entidad>UseCaseTest` (Mockito, sin Spring) | `UnitOfMeasureUseCaseTest` |

- Clase concreta con `@RequiredArgsConstructor`; recibe el gateway y el `java.time.Clock` por constructor.
- Sin logs. Las reglas de negocio se agregan decidiéndolas una por una y se documentan en el ADR de la entidad.
- Si no hay reglas, solo delega. Si las hay, se validan antes de llamar al gateway de escritura y terminan
  con la excepción del dominio correspondiente (`CategoryUseCase`, `ProductUseCase`).
- Si una regla necesita datos de otra entidad, el caso de uso recibe también el gateway de esa entidad
  (`ProductUseCase` recibe `CategoryRepository` y `UnitOfMeasureRepository`).

### 4. Registro del bean: `applications/app-service`

- Agregar un método `@Bean` para `<Entidad>UseCase` en `...config.UseCaseConfig`, que recibe el bean `Clock`.

### 5. API: `infrastructure/entry-points/reactive-web`

| Crear                                                                       | Ejemplo                       |
|-----------------------------------------------------------------------------|-------------------------------|
| DTO de entrada `...reactiveweb.<entidad>.dto.<Entidad>Request`              | `UnitOfMeasureRequest`        |
| DTO de salida `...reactiveweb.<entidad>.dto.<Entidad>Response`              | `UnitOfMeasureResponse`       |
| Handler `...reactiveweb.<entidad>.<Entidad>Handler`                         | `UnitOfMeasureHandler`        |
| Rutas en `...reactiveweb.RouterRest`                                        | `/api/v1/units-of-measure`    |
| Test `<Entidad>RouterTest` (`WebTestClient` sobre `RouterRest`)             | `UnitOfMeasureRouterTest`     |

- DTOs con `@Data @Builder @NoArgsConstructor @AllArgsConstructor`.
- El DTO de salida incluye `createdAt` y `updatedAt`; el de entrada **no**. Al actualizar, el handler arma el
  record con ambas fechas en `null`.
- Un solo DTO de entrada para crear y actualizar, con Bean Validation y mensajes explícitos en inglés.
  Los límites coinciden con las columnas de la tabla.
- Ruta base `/api/v1/<entidades-en-plural-con-guiones>`, con las mismas operaciones y códigos que UnitOfMeasure.
  Las rutas propias de la entidad (por ejemplo, `/{id}/children` en Category) se documentan en su ADR.
- El método `routerFunction` de `RouterRest` recibe un parámetro más por cada handler nuevo; los tests de
  router de las otras entidades le pasan un `mock` de ese handler.
- Todas las respuestas se arman con `Responses` (`ApiResponse`); las excepciones del dominio y los errores
  no previstos los traduce `ErrorHandler`, que no se modifica al agregar una entidad (solo al agregar una
  clase base de excepción, ADR 0012).

### 6. Documentación y verificación

- Si la entidad requiere una decisión nueva (por ejemplo, conversiones o reglas de negocio), se registra en un ADR nuevo.
- `./mvnw verify` desde `inventory/catalog` debe pasar con la cobertura cumplida en todos los módulos.
  Incluye `AppServiceApplicationTest`, que levanta la aplicación completa (ADR 0014).

## Entidades con jerarquía y reglas

`Category` sigue los mismos 6 pasos y agrega lo siguiente (detalle en el ADR 0016):

### Relación con el padre

- El record tiene `parentCategoryId` (`UUID`, nulo = raíz). El dominio guarda solo el id del padre, no el objeto.
- La migración `V2__create_category.sql` declara la llave foránea con nombre propio
  (`category_parent_category_id_fk`) para que el adaptador la distinga del índice único.
- La unicidad es **por padre** y sin distinguir mayúsculas: índice único parcial sobre
  `(parent_category_id, lower(name)) NULLS NOT DISTINCT WHERE active`. `NULLS NOT DISTINCT` hace que las
  raíces (padre nulo) también compitan entre sí.
- El gateway agrega `findChildren(UUID)`, que devuelve solo los hijos **directos** y activos.

### Reglas en el caso de uso

| Regla                                           | Operación          | Cómo se valida en `CategoryUseCase`                      | Excepción (HTTP)                           |
|-------------------------------------------------|--------------------|----------------------------------------------------------|--------------------------------------------|
| El padre existe y está activo                   | `create`, `update` | `findById` del padre                                     | `ParentCategoryNotFoundException` (404)    |
| Sin ciclos                                      | `update`           | Sube por los ancestros del nuevo padre con `expand` y comprueba que la categoría no esté entre ellos | `CategoryCycleException` (409) |
| Máximo 3 niveles (raíz = 1)                     | `create`, `update` | Ancestros del padre + 1 (al crear) o + altura del subárbol que se mueve (al actualizar), calculada con `findChildren` | `CategoryMaxDepthExceededException` (409) |
| No borrar con hijos activos                     | `delete`           | `findChildren(id).hasElements()`                         | `CategoryHasActiveChildrenException` (409) |
| `children` de una categoría inexistente         | `findChildren`     | `findById` antes de listar                               | `CategoryNotFoundException` (404)          |

- El máximo de niveles es la constante `CategoryUseCase.MAX_DEPTH`.
- Si el padre es nulo (raíz), `create` y `update` van directo al gateway: no hay ancestros que revisar.
- La llave foránea queda como respaldo: si el padre se borra entre la validación y la escritura, el adaptador
  también responde `ParentCategoryNotFoundException`.
- El test del caso de uso arma un árbol de ejemplo con Mockito (`Ropa > Camisas > Manga corta`) y cubre
  cada regla, incluido que no se llame al gateway de escritura cuando la regla falla.

### API

- `PUT` reemplaza la categoría completa: un cuerpo sin `parentCategoryId` la deja como raíz.
- `GET /api/v1/categories/{id}/children` lista los hijos directos; responde 404 si `{id}` no existe.

## Entidades que referencian a otras

`Product` sigue los mismos 6 pasos y agrega lo siguiente (detalle en el ADR 0017):

### Referencias

- El record guarda solo los ids (`categoryId`, `baseUnitOfMeasureId`), y la respuesta de la API también.
- La migración `V3__create_product.sql` declara una llave foránea con nombre propio por cada referencia; el
  adaptador traduce cada una a la excepción 404 de la entidad referenciada (`CategoryNotFoundException`,
  `UnitOfMeasureNotFoundException`) y cualquier otra violación al duplicado del `sku`.
- El caso de uso valida que las entidades referenciadas existan **antes** de escribir; la llave foránea queda
  como respaldo.

### Borrado de la entidad referenciada

- Una entidad referenciada no se puede borrar si tiene registros activos que la usan. Para eso el gateway de
  quien referencia ofrece `existsBy<Referencia>` (`existsByCategoryId`, `existsByBaseUnitOfMeasureId`), y el
  caso de uso de la entidad referenciada lo consulta en `delete`.
- Al agregar una entidad que referencia a otra, hay que tocar también el caso de uso de la referenciada, su
  bean en `UseCaseConfig` (recibe un gateway más) y su ADR.

### Campos inmutables

- `sku`, `baseUnitOfMeasureId` y `type` no cambian después de crear el producto. El `PUT` usa el mismo DTO;
  el caso de uso lee el registro actual y, si uno de esos valores es distinto, responde 409 con una excepción
  `Product<Campo>ChangeNotAllowedException` que extiende `ConflictException`.

### Enum y búsqueda sin mayúsculas

- `ProductType` es un enum en `domain/model`; en la tabla es `VARCHAR` con `CHECK`, y R2DBC lo mapea solo.
  Un valor desconocido en el cuerpo de la petición responde 400.
- La unicidad del `sku` usa un índice sobre `lower(sku)`, y `findBySku` es una `@Query` con `lower(...)` en
  ambos lados.

### API

- `GET /api/v1/categories/{id}/products` cuelga de categorías pero lo atiende `ProductHandler`, porque devuelve
  productos.

## Campos de auditoría

Transversal a todas las entidades (detalle en el ADR 0018):

| Operación | Caso de uso                                       | Adaptador                                          |
|-----------|---------------------------------------------------|----------------------------------------------------|
| `create`  | pasa `clock.instant()` a `create`                 | guarda esa fecha en `created_at` y `updated_at`    |
| `update`  | arma el record con `updatedAt = clock.instant()`  | conserva `created_at` de la fila actual            |
| `delete`  | pasa `clock.instant()` a `delete`                 | `deactivate` pone `active = FALSE` y `updated_at`  |

- La hora es siempre la del servidor, en UTC. El cliente no puede mandarla.
- El bean `Clock` de `UseCaseConfig` avanza de a microsegundos, la precisión de `TIMESTAMPTZ`.
- Los tests de casos de uso usan `Clock.fixed(...)` y comprueban la fecha que llega al gateway; los del adaptador
  usan fechas fijas con microsegundos y comprueban que se guardan y se leen iguales.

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

## Probar en local

Detalle en el ADR 0019. Todos los comandos se ejecutan desde `inventory/catalog`.

### 1. Variables y base de datos

```bash
cp deployment/local/.env.example deployment/local/.env          # solo la primera vez; ajustar si hace falta
docker compose -f deployment/local/compose.yaml --env-file deployment/local/.env up -d
```

- PostgreSQL 18 queda en `localhost:5433`, con los datos en el volumen `catalog-postgres-data`.
- Para detenerlo: `docker compose -f deployment/local/compose.yaml --env-file deployment/local/.env down`.
  Con `down -v` también se borran los datos.

### 2. Aplicación

Hay dos formas; las dos usan las variables de `deployment/local/.env`:

- **Desde el IDE o Maven**: cargar las variables en la configuración de ejecución de `AppServiceApplication`
  (en IntelliJ, *Environment variables* acepta pegar el contenido del `.env`), o exportarlas en la terminal y
  ejecutar el jar:

  ```bash
  set -a && . deployment/local/.env && set +a
  ./mvnw -pl applications/app-service -am package -DskipTests
  java -jar applications/app-service/target/app-service-0.0.1-SNAPSHOT.jar
  ```

- **En contenedor**, con la misma imagen que irá a Kubernetes:

  ```bash
  docker build -f deployment/Dockerfile -t valentina/catalog:local .
  docker run --rm --name catalog-app --env-file deployment/local/.env \
    -e CATALOG_DB_HOST=host.docker.internal -p 8080:8080 valentina/catalog:local
  ```

En ambos casos `http://localhost:8080/actuator/health` debe responder `"status":"UP"`.

### 3. Bruno

- Abrir la colección `inventory/catalog/bruno/` en Bruno (*Open Collection*) y elegir el entorno **local**.
- Correr las carpetas en orden (`Unidades de medida`, `Categorias`, `Productos`, `Borrados`) o la colección
  completa con el runner: los requests guardan los ids que usan los siguientes.
- Cada request tiene assertions de `status` y `type`. Se puede correr varias veces: los códigos, nombres y SKUs
  llevan un sufijo nuevo en cada corrida.
- Desde la terminal: `npx @usebruno/cli run --env local`, dentro de `bruno/`.
- Un endpoint o regla nueva agrega sus requests a la colección.
