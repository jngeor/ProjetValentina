# 0018. Campos de auditoría

- Estado: Aceptada
- Fecha: 2026-12-17

## Contexto

El ADR 0017 dejó la auditoría como un ticket propio y transversal a todas las entidades. Saber cuándo se creó y
cuándo cambió por última vez un registro es básico para un ERP: soporte, conciliaciones y, más adelante,
sincronización entre módulos.

Todavía no hay autenticación, así que no se puede saber **quién** hizo el cambio.

## Decisión

### Campos

Todas las entidades (`UnitOfMeasure`, `Category`, `Product`) tienen dos campos más, al final del record:

| Campo       | Tipo Java | Columna                                | Obligatorio |
|-------------|-----------|----------------------------------------|-------------|
| `createdAt` | `Instant` | `created_at TIMESTAMPTZ NOT NULL`      | Sí          |
| `updatedAt` | `Instant` | `updated_at TIMESTAMPTZ NOT NULL`      | Sí          |

- `TIMESTAMPTZ` en PostgreSQL e `Instant` en Java: siempre en UTC.
- `createdBy` y `updatedBy` quedan para cuando exista autenticación.
- Los campos están en el **modelo de dominio** y en la entidad de persistencia, porque los asigna el caso de uso.

### Quién asigna las fechas

El **caso de uso**, con la hora del servidor de un `java.time.Clock` que recibe por constructor:

| Operación | `createdAt`                 | `updatedAt`   |
|-----------|-----------------------------|---------------|
| `create`  | ahora                       | ahora         |
| `update`  | se conserva el de la tabla  | ahora         |
| `delete`  | se conserva                 | ahora         |

- El cliente **nunca** manda las fechas: los DTOs de entrada no las tienen. En `update`, el handler arma el
  record con `createdAt` y `updatedAt` nulos, el caso de uso pone `updatedAt` y el adaptador conserva el
  `createdAt` de la fila actual, que ya lee para comprobar que existe.
- El borrado lógico (`active = false`) también es un cambio y actualiza `updatedAt`.
- El `Clock` es un bean de `UseCaseConfig` basado en `Clock.systemUTC()` que avanza de a microsegundos, la
  precisión de `TIMESTAMPTZ`. Así, la fecha que devuelve una escritura es la misma que se lee después.
- En los tests de los casos de uso se usa `Clock.fixed(...)`.
- Se descartó la auditoría de Spring Data (`@CreatedDate`, `@LastModifiedDate`) porque con records inmutables
  necesita métodos *wither*, y también asignarlas en la base de datos con `DEFAULT` y triggers, porque la
  aplicación tendría que volver a leer la fila para conocerlas.

### Gateways

Las fechas llegan al adaptador así:

| Operación                                  | Cambio                                                        |
|--------------------------------------------|---------------------------------------------------------------|
| `create(..., Instant createdAt)`           | Parámetro nuevo; el adaptador lo usa para ambos campos.        |
| `update(<Entidad>)`                        | Sin cambio de firma; el record llega con `updatedAt`.          |
| `delete(UUID id, Instant deletedAt)`       | Parámetro nuevo; `deactivate` pone `updated_at = deletedAt`.   |

### Migración

`V4__add_audit_columns.sql` agrega las dos columnas a las tres tablas. Las filas existentes se llenan con
`DEFAULT now()` y luego se **quita el `DEFAULT`**: si la aplicación no manda una fecha, el `INSERT` falla por
`NOT NULL` en vez de guardar un valor que no viene del caso de uso.

### API

Las respuestas de las tres entidades incluyen `createdAt` y `updatedAt` en ISO-8601 UTC, por ejemplo
`"2026-12-17T15:30:00.123456Z"`.

## Consecuencias

- Toda entidad nueva lleva `createdAt` y `updatedAt`, y su caso de uso recibe el `Clock`.
- Los gateways de escritura cambian de firma: `create` y `delete` reciben la fecha.
- Las fechas de las filas creadas antes de la migración V4 no son reales: son la hora en que se aplicó.
- Al agregar la autenticación habrá que decidir `createdBy` y `updatedBy` en un ADR nuevo.
