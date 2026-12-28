# 0021. Sucursal (Branch)

- Estado: Aceptada
- Fecha: 2026-12-26

## Contexto

La empresa opera en una o más sucursales. `catalog` es el servicio de datos maestros del ERP (ADR 0002 de la
raíz), así que la sucursal es una entidad propia. Los almacenes, que vienen en otro ticket, pertenecen a una
sucursal.

Hay **una sola empresa por despliegue**: cada empresa tiene su propio entorno, y por eso la sucursal no guarda a
qué empresa pertenece.

## Decisión

### Record

```java
public record Branch(UUID id, String code, String name, String address, Instant createdAt, Instant updatedAt)
```

- Paquete: `pe.valentina.catalog.domain.model.branch`.
- `id` es un **UUID v4**, que genera el adaptador.
- **Sin validaciones** en el record, igual que las demás entidades (ADR 0004).
- `createdAt` y `updatedAt` los asigna el caso de uso con el reloj del servidor (ADR 0018).

### Campos

| Campo     | Tipo Java | Columna (`branch`)     | Obligatorio | Largo máx. | Único                                                     |
|-----------|-----------|------------------------|-------------|------------|-----------------------------------------------------------|
| `id`      | `UUID`    | `id UUID PRIMARY KEY`  | Sí          | —          | Sí (llave primaria)                                       |
| `code`    | `String`  | `code VARCHAR(20)`     | Sí          | 20         | Sí, entre las sucursales activas, sin distinguir mayúsculas |
| `name`    | `String`  | `name VARCHAR(100)`    | Sí          | 100        | Sí, entre las sucursales activas, sin distinguir mayúsculas |
| `address` | `String`  | `address VARCHAR(250)` | No          | 250        | No                                                        |

- `address` es texto libre; no hay ubigeo por ahora.
- La tabla tiene además la columna `active` del borrado lógico (ADR 0006) y las de auditoría (ADR 0018). Se
  crea en `V7__create_branch.sql`.
- La unicidad se aplica con dos índices únicos parciales, `branch_code_active_uk` sobre `lower(code)` y
  `branch_name_active_uk` sobre `lower(name)`, ambos `WHERE active`. El adaptador traduce el del nombre a
  `DuplicateBranchNameException` y cualquier otra violación a `DuplicateBranchCodeException` (409).
- La API valida los mismos límites en `BranchRequest` (ADR 0011).

### Reglas

1. `code` **no cambia** después de crear la sucursal: `BranchUseCase.update` lee la sucursal actual y, si el código
   es distinto, termina con `BranchCodeChangeNotAllowedException` (409). La comparación es exacta, igual que con el
   `sku` del producto (ADR 0017): `suc-001` no es igual a `SUC-001`.
2. `PUT` reemplaza la sucursal completa: si no se envía `address`, queda sin dirección.
3. No se puede borrar una sucursal con almacenes activos: `BranchUseCase.delete` termina con
   `BranchHasActiveWarehousesException` (409). Se agregó con los almacenes (ADR 0022).

### Gateway

`pe.valentina.catalog.domain.model.branch.gateways.BranchRepository`:

| Operación                                                              | Retorno        | Notas                                         |
|------------------------------------------------------------------------|----------------|-----------------------------------------------|
| `create(String code, String name, String address, Instant createdAt)`  | `Mono<Branch>` | La implementación genera el UUID v4.          |
| `findById(UUID id)`                                                    | `Mono<Branch>` | `Mono` vacío si no existe o está borrada.     |
| `findByCode(String code)`                                              | `Mono<Branch>` | Sin distinguir mayúsculas; vacío si no existe. |
| `findAll()`                                                            | `Flux<Branch>` | Solo las activas.                             |
| `update(Branch branch)`                                                | `Mono<Branch>` | Conserva el `createdAt` guardado.             |
| `delete(UUID id, Instant deletedAt)`                                   | `Mono<Void>`   | Borrado lógico.                               |

- `update` y `delete` terminan con `BranchNotFoundException` (404) si la sucursal no existe o ya está borrada.
- `create` y `update` terminan con la excepción de duplicado (409) que corresponda.

### API

| Método   | Ruta                            | Respuesta                                 |
|----------|---------------------------------|-------------------------------------------|
| `POST`   | `/api/v1/branches`              | `201` con la sucursal creada              |
| `GET`    | `/api/v1/branches`              | `200` con las sucursales activas          |
| `GET`    | `/api/v1/branches/code/{code}`  | `200`, o `404` si no existe               |
| `GET`    | `/api/v1/branches/{id}`         | `200`, o `404` si no existe               |
| `PUT`    | `/api/v1/branches/{id}`         | `200` con la sucursal actualizada         |
| `DELETE` | `/api/v1/branches/{id}`         | `200` sin `data`                          |

### Fuera de este ticket

- **Almacenes.** Se agregan en el ADR 0022.
- **Datos de la empresa** (RUC, razón social). Se decide dónde viven cuando algo los use.

## Consecuencias

- `RouterRest.routerFunction` recibe un handler más, así que los tests de las demás rutas pasan un mock de
  `BranchHandler`.
- Para corregir un código mal escrito hay que borrar la sucursal y crearla de nuevo, con otro `id`.
