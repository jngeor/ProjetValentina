# 0012. Excepciones de dominio

- Estado: Aceptada
- Fecha: 2026-12-09

## Contexto

Hasta ahora el dominio no tenía excepciones propias (ver ADR 0002):

- El código duplicado se detectaba en `reactive-web` por `DataIntegrityViolationException`, una excepción
  de Spring Data que salía del adaptador. El punto de entrada dependía así de un detalle de persistencia.
- El 409 tenía un mensaje genérico, que no distinguiría un duplicado de otras violaciones de integridad.
- `delete` terminaba sin error aunque el registro no existiera, y la API respondía 200 (ver ADR 0011).

## Decisión

### Clases base

En `domain/model`, paquete `pe.valentina.inventory.catalog.domain.model.exceptions`:

| Clase base                   | Significado                                                  | Respuesta HTTP   |
|------------------------------|--------------------------------------------------------------|------------------|
| `NotFoundException`          | El registro no existe (o está desactivado)                   | 404 `NOT_FOUND`  |
| `DuplicateException`         | Otro registro activo ya tiene ese valor único                | 409 `CONFLICT`   |
| `ConflictException`          | La operación rompe una regla de negocio dado el estado actual (no es un duplicado) | 409 `CONFLICT`   |

- `ConflictException` se agregó el 2026-12-12 con Category (ADR 0016): ciclos en la jerarquía, exceso de
  niveles y borrado con hijos activos no son duplicados, y no debían heredar de `DuplicateException`.
- Son **abstractas**, extienden `RuntimeException` y solo reciben el mensaje.

### Excepciones por clase del dominio

- Cada clase del dominio tiene **sus propias excepciones**, que extienden las bases, en el subpaquete
  `exceptions` de su paquete:
  `...domain.model.unitofmeasure.exceptions.UnitOfMeasureNotFoundException`.
- Nombres: `<Entidad>NotFoundException` y `Duplicate<Entidad><Campo>Exception`. Las que extienden
  `ConflictException` llevan el nombre de la regla que rompen: `<Entidad><Regla>Exception`
  (por ejemplo, `CategoryHasActiveChildrenException`).
- El mensaje está en inglés e incluye el dato que falló:

| Excepción                              | Constructor     | Mensaje                                         |
|----------------------------------------|-----------------|-------------------------------------------------|
| `UnitOfMeasureNotFoundException`       | `(UUID id)`     | `Unit of measure not found: <id>`               |
| `DuplicateUnitOfMeasureCodeException`  | `(String code)` | `Unit of measure code already exists: <code>`   |

### Quién las lanza

- El **adaptador** traduce lo técnico al dominio:
  - `update` y `delete` sobre un registro inexistente → `<Entidad>NotFoundException` (se mantiene el `WARN`, ADR 0009).
  - `DataIntegrityViolationException` en `create` y `update` → `Duplicate<Entidad><Campo>Exception`.
    Hoy la única restricción de `unit_of_measure` es el código único; si una tabla tiene más
    restricciones (por ejemplo, llaves foráneas), el adaptador deberá distinguirlas.
- Las **búsquedas** (`findById`, `findByCode`) siguen devolviendo `Mono` vacío: buscar algo que no existe
  no es un error, y el handler responde 404.

### Quién las traduce

- `ErrorHandler` reconoce solo las **clases base** y usa el mensaje de la excepción como `data`.
  Agregar una clase del dominio no cambia el `ErrorHandler`; agregar una clase base, sí.

## Consecuencias

- `reactive-web` ya no depende de Spring Data (`spring-tx`).
- `DELETE` de un registro inexistente responde 404.
- `domain/model` deja de tener solo records e interfaces (se actualiza el ADR 0002). Las excepciones no
  tienen lógica, así que el módulo sigue excluido de la cobertura (ADR 0007).
- Cada clase del dominio nueva suma sus clases de excepción.
