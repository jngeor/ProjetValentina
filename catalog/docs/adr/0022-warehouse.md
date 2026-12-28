# 0022. Almacén (Warehouse)

- Estado: Aceptada
- Fecha: 2026-12-26

## Contexto

Los productos se guardan en almacenes, y cada almacén está en una sucursal (ADR 0021). Una sucursal puede tener
muchos almacenes, o ninguno. `catalog` guarda solo los datos maestros del almacén; el stock y los movimientos irán en
otro microservicio (ADR 0002 de la raíz).

## Decisión

### Record

```java
public record Warehouse(UUID id, UUID branchId, String code, String name, String address,
                        Instant createdAt, Instant updatedAt)
```

- Paquete: `pe.valentina.catalog.domain.model.warehouse`.
- `id` es un **UUID v4**, que genera el adaptador.
- `branchId` es solo el id de la sucursal, no el objeto. La respuesta de la API también trae solo el id.
- **Sin validaciones** en el record, igual que las demás entidades (ADR 0004).
- `createdAt` y `updatedAt` los asigna el caso de uso con el reloj del servidor (ADR 0018).

### Campos

| Campo      | Tipo Java | Columna (`warehouse`)  | Obligatorio | Largo máx. | Único                                   |
|------------|-----------|------------------------|-------------|------------|-----------------------------------------|
| `id`       | `UUID`    | `id UUID PRIMARY KEY`  | Sí          | —          | Sí (llave primaria)                     |
| `branchId` | `UUID`    | `branch_id UUID`       | Sí          | —          | No (llave foránea a `branch`)           |
| `code`     | `String`  | `code VARCHAR(20)`     | Sí          | 20         | Sí, en toda la empresa                  |
| `name`     | `String`  | `name VARCHAR(100)`    | Sí          | 100        | Sí, dentro de la misma sucursal         |
| `address`  | `String`  | `address VARCHAR(250)` | No          | 250        | No                                      |

- La unicidad se revisa solo entre los almacenes activos y sin distinguir mayúsculas. El código identifica al almacén
  por sí solo; el nombre se puede repetir en otra sucursal, así cada una puede tener su "Principal".
- La tabla tiene además la columna `active` del borrado lógico (ADR 0006) y las de auditoría (ADR 0018). Se
  crea en `V8__create_warehouse.sql`.
- El adaptador traduce los errores de la base de datos:

| Restricción                        | Excepción                               |
|------------------------------------|-----------------------------------------|
| `warehouse_branch_id_fk`           | `BranchNotFoundException` (404)         |
| `warehouse_branch_name_active_uk`  | `DuplicateWarehouseNameException` (409) |
| `warehouse_code_active_uk`         | `DuplicateWarehouseCodeException` (409) |

- La API valida los mismos límites en `WarehouseRequest` (ADR 0011).

### Reglas

1. La sucursal debe existir al crear el almacén: el caso de uso lo valida antes de escribir
   (`BranchNotFoundException`, 404), y la llave foránea queda como respaldo.
2. `code` **no cambia** después de crear el almacén (`WarehouseCodeChangeNotAllowedException`, 409). La comparación es
   exacta, igual que en la sucursal.
3. La sucursal del almacén **no cambia** (`WarehouseBranchChangeNotAllowedException`, 409). Cuando haya movimientos,
   cambiarla alteraría el historial.
4. `PUT` reemplaza el almacén completo: si no se envía `address`, queda sin dirección.
5. No se puede borrar una sucursal con almacenes activos: `BranchUseCase.delete` termina con
   `BranchHasActiveWarehousesException` (409).
6. El borrado del almacén no tiene restricciones por ahora. Se revisa cuando exista el stock.

### Gateway

`pe.valentina.catalog.domain.model.warehouse.gateways.WarehouseRepository`:

| Operación                                                                            | Retorno           | Notas                                          |
|--------------------------------------------------------------------------------------|-------------------|------------------------------------------------|
| `create(UUID branchId, String code, String name, String address, Instant createdAt)` | `Mono<Warehouse>` | La implementación genera el UUID v4.           |
| `findById(UUID id)`                                                                  | `Mono<Warehouse>` | `Mono` vacío si no existe o está borrado.      |
| `findByCode(String code)`                                                            | `Mono<Warehouse>` | Sin distinguir mayúsculas; vacío si no existe. |
| `findAll()`                                                                          | `Flux<Warehouse>` | Solo los activos.                              |
| `findByBranchId(UUID branchId)`                                                      | `Flux<Warehouse>` | Solo los activos de la sucursal.               |
| `existsByBranchId(UUID branchId)`                                                    | `Mono<Boolean>`   | Si la sucursal tiene almacenes activos.        |
| `update(Warehouse warehouse)`                                                        | `Mono<Warehouse>` | Conserva el `createdAt` guardado.              |
| `delete(UUID id, Instant deletedAt)`                                                 | `Mono<Void>`      | Borrado lógico.                                |

- `update` y `delete` terminan con `WarehouseNotFoundException` (404) si el almacén no existe o ya está borrado.

### API

| Método   | Ruta                                | Respuesta                                                     |
|----------|-------------------------------------|---------------------------------------------------------------|
| `POST`   | `/api/v1/warehouses`                | `201` con el almacén creado                                   |
| `GET`    | `/api/v1/warehouses`                | `200` con los almacenes activos                               |
| `GET`    | `/api/v1/warehouses/code/{code}`    | `200`, o `404` si no existe                                   |
| `GET`    | `/api/v1/warehouses/{id}`           | `200`, o `404` si no existe                                   |
| `GET`    | `/api/v1/branches/{id}/warehouses`  | `200` con los activos de la sucursal, o `404` si esta no existe |
| `PUT`    | `/api/v1/warehouses/{id}`           | `200` con el almacén actualizado                              |
| `DELETE` | `/api/v1/warehouses/{id}`           | `200` sin `data`                                              |

`GET /api/v1/branches/{id}/warehouses` cuelga de sucursales pero lo atiende `WarehouseHandler`, porque devuelve
almacenes.

### Fuera de este ticket

- **Ubicaciones internas** (pasillos, estantes).

## Consecuencias

- `BranchUseCase` recibe también el gateway de almacenes, y `WarehouseUseCase` el de sucursales.
- Un almacén creado en la sucursal equivocada se corrige borrándolo y creándolo de nuevo, con otro `id`.
- `RouterRest.routerFunction` recibe un handler más, así que los tests de las demás rutas pasan un mock de
  `WarehouseHandler`.
