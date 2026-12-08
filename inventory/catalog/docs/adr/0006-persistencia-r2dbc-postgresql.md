# 0006. Persistencia con R2DBC y PostgreSQL

- Estado: Aceptada
- Fecha: 2026-12-06

## Contexto

Los gateways del dominio son reactivos (ver ADR 0003) y necesitan una implementación de persistencia.
La base de datos es PostgreSQL.

## Decisión

### Módulo

- `infrastructure/driven-adapters/r2dbc-postgresql`, paquete
  `pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql`, con un subpaquete por clase del dominio
  (ver ADR 0001).
- Tecnología: **Spring Data R2DBC** con el driver `r2dbc-postgresql`.

### Estructura por clase del dominio

Para cada clase del dominio (por ejemplo, `UnitOfMeasure`):

| Clase                          | Visibilidad          | Rol                                                          |
|--------------------------------|----------------------|--------------------------------------------------------------|
| `UnitOfMeasureEntity`          | De paquete (record)  | Mapeo de la tabla.                                           |
| `UnitOfMeasureEntityRepository`| De paquete           | `ReactiveCrudRepository` de Spring Data.                     |
| `UnitOfMeasureAdapter`         | Pública              | Implementa el gateway del dominio y convierte entidad ↔ record. |

- Convención de nombre del adaptador: **`<Entidad>Adapter`** (no `<Entidad>RepositoryAdapter`).
- La creación usa `R2dbcEntityTemplate.insert`, porque el `id` se genera en el adaptador (UUID v4)
  y `save` lo trataría como una actualización.

### Borrado lógico

- **Siempre** se usa borrado lógico, nunca borrado físico.
- Cada tabla tiene la columna `active`. El record del dominio **no** la expone.
- Las consultas (`find*`) y `update` solo ven registros activos.
- `delete` marca el registro con `active = false`.
- La unicidad de campos de negocio se garantiza solo entre registros activos, con un **índice único parcial**.
  Por ejemplo, `unit_of_measure_code_active_uk ON unit_of_measure (code) WHERE active`.
  Así se puede volver a crear un código que fue borrado.

### Migraciones

- **Flyway**, con migraciones versionadas en los recursos del propio módulo: `src/main/resources/db/migration`
  (`V1__create_unit_of_measure.sql`, ...).

### Tests

- Tests de integración contra un PostgreSQL real con **Testcontainers** (`postgres:18-alpine`)
  y `@ServiceConnection` de Spring Boot (requiere `testcontainers-r2dbc`).
- El módulo tiene una `TestApplication` propia en los tests, porque no incluye una aplicación ejecutable
  ni `application.yaml` (ver ADR 0005).

## Consecuencias

- Los datos nunca se pierden por un `delete`; las tablas crecen con registros inactivos.
- Toda tabla nueva debe incluir `active` y, si tiene campos únicos de negocio, su índice único parcial.
- Las migraciones viajan con el módulo que es dueño de las tablas.
- Correr los tests requiere Docker disponible.
