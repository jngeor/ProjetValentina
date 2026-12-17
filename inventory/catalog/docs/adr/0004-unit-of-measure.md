# 0004. Unidad de medida (UnitOfMeasure)

- Estado: Aceptada
- Fecha: 2026-12-06

## Contexto

`UnitOfMeasure` es la primera clase del dominio de `catalog`. Hay que definir su forma y su contrato de acceso a datos.

## Decisión

### Record

```java
public record UnitOfMeasure(UUID id, String code, String name)
```

- Paquete: `pe.valentina.inventory.catalog.domain.model.unitofmeasure`.
- `id` es un **UUID v4**.
- **Sin validaciones** en el record.
- Desde el ADR 0018 el record termina con `Instant createdAt, Instant updatedAt`, y `create` y `delete` del
  gateway reciben la fecha que asigna el caso de uso.
- **Sin conversiones ni unidad padre** por ahora. Las conversiones entre unidades (universales o por empaque
  de producto, con factor `BigDecimal`) se diseñarán cuando exista `Product`. `Product` ya existe (ADR 0017),
  y las conversiones quedaron para un ticket propio.

### Campos

| Campo  | Tipo Java | Columna (`unit_of_measure`) | Obligatorio | Largo máx. | Único                          |
|--------|-----------|-----------------------------|-------------|------------|--------------------------------|
| `id`   | `UUID`    | `id UUID PRIMARY KEY`       | Sí          | —          | Sí (llave primaria)            |
| `code` | `String`  | `code VARCHAR(10)`          | Sí          | 10         | Sí, entre las unidades activas |
| `name` | `String`  | `name VARCHAR(100)`         | Sí          | 100        | No                             |

- La tabla también tiene la columna `active` del borrado lógico, que no forma parte del record (ver ADR 0006).
- La unicidad de `code` se aplica con el índice único parcial `unit_of_measure_code_active_uk ... WHERE active`.
- La API valida los mismos límites en el DTO de entrada (ver ADR 0011).

### Gateway

`pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository`:

| Operación                              | Retorno                 | Notas                                       |
|----------------------------------------|-------------------------|---------------------------------------------|
| `create(String code, String name)`     | `Mono<UnitOfMeasure>`   | La implementación genera el UUID v4.        |
| `findById(UUID id)`                    | `Mono<UnitOfMeasure>`   |                                             |
| `findByCode(String code)`              | `Mono<UnitOfMeasure>`   |                                             |
| `findAll()`                            | `Flux<UnitOfMeasure>`   |                                             |
| `update(UnitOfMeasure unitOfMeasure)`  | `Mono<UnitOfMeasure>`   |                                             |
| `delete(UUID id)`                      | `Mono<Void>`            |                                             |

- Cuando el registro no existe, `findById` y `findByCode` devuelven un **`Mono` vacío**, y `update` y `delete`
  terminan con `UnitOfMeasureNotFoundException` (ver ADR 0012).
- Si el código ya lo tiene otra unidad activa, `create` y `update` terminan con
  `DuplicateUnitOfMeasureCodeException` (ver ADR 0012).
- Desde `Product` (ADR 0017), no se puede borrar una unidad que sea la unidad base de productos activos:
  `UnitOfMeasureUseCase.delete` termina con `UnitOfMeasureHasActiveProductsException` (409).

## Consecuencias

- Quien crea una unidad no elige su `id`; lo asigna la implementación del gateway.
- Al no haber validaciones en el record, deberán ubicarse en otra capa cuando se definan.
- Agregar conversiones más adelante cambiará este modelo y requerirá un nuevo ADR.
