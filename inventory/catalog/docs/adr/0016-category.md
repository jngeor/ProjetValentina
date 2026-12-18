# 0016. Categoría (Category)

- Estado: Aceptada
- Fecha: 2026-12-12

## Contexto

`Category` es la segunda clase del dominio de `catalog`. Agrupa los productos en una jerarquía de categorías
y subcategorías. Sigue la estructura de `UnitOfMeasure` (ADR 0004), pero agrega una relación con su categoría
padre y reglas sobre esa jerarquía.

## Decisión

### Record

```java
public record Category(UUID id, String name, String description, UUID parentCategoryId)
```

- Paquete: `pe.valentina.inventory.catalog.domain.model.category`.
- `id` es un **UUID v4**.
- **Sin validaciones** en el record.
- Desde el ADR 0018 el record termina con `Instant createdAt, Instant updatedAt`, y `create` y `delete` del
  gateway reciben la fecha que asigna el caso de uso.
- **Sin código** (a diferencia de `UnitOfMeasure`).
- `parentCategoryId` nulo indica una **categoría raíz**.

### Campos

| Campo              | Tipo Java | Columna (`category`)                                  | Obligatorio | Largo máx. | Único                                                      |
|--------------------|-----------|-------------------------------------------------------|-------------|------------|------------------------------------------------------------|
| `id`               | `UUID`    | `id UUID PRIMARY KEY`                                 | Sí          | —          | Sí (llave primaria)                                        |
| `name`             | `String`  | `name VARCHAR(100)`                                   | Sí          | 100        | Sí, entre las categorías activas con el mismo padre        |
| `description`      | `String`  | `description VARCHAR(255)`                            | No          | 255        | No                                                         |
| `parentCategoryId` | `UUID`    | `parent_category_id UUID REFERENCES category (id)`    | No          | —          | No                                                         |

- La tabla también tiene la columna `active` del borrado lógico, que no forma parte del record (ver ADR 0006).
- La unicidad de `name` **no distingue mayúsculas de minúsculas** ("Ropa" y "ropa" chocan) y se aplica con el
  índice único parcial `category_parent_name_active_uk` sobre `(parent_category_id, lower(name)) WHERE active`,
  con `NULLS NOT DISTINCT` para que las categorías raíz tampoco repitan nombre (requiere PostgreSQL 15 o
  superior; usamos 18).
- La llave foránea `parent_category_id → category (id)` es un respaldo: el padre se valida antes en el usecase.
- La API valida los mismos límites en el DTO de entrada (ver ADR 0011).

### Reglas de la jerarquía

Se aplican en el usecase (ADR 0010):

| Regla                                                                       | Cuándo                         | Excepción                             | HTTP |
|-----------------------------------------------------------------------------|--------------------------------|---------------------------------------|------|
| El padre debe existir y estar activo                                        | `create`, `update`             | `ParentCategoryNotFoundException`     | 404  |
| Una categoría no puede tener como padre a sí misma ni a un descendiente     | `update`                       | `CategoryCycleException`              | 409  |
| La jerarquía tiene **3 niveles como máximo** (raíz = 1, hijo = 2, nieto = 3) | `create`, `update`             | `CategoryMaxDepthExceededException`   | 409  |
| No se puede borrar una categoría con hijos activos                          | `delete`                       | `CategoryHasActiveChildrenException`  | 409  |
| No se puede borrar una categoría con productos activos (desde ADR 0017)     | `delete`                       | `CategoryHasActiveProductsException`  | 409  |

- El ciclo se detecta recorriendo **todos los ancestros** del nuevo padre.
- Al cambiar el padre en `update` se cuenta también la profundidad de los **descendientes** de la categoría:
  el nivel del nuevo padre más la altura del subárbol que se mueve no puede pasar de 3.
- El máximo de 3 niveles es una decisión provisional; cambiarlo es cambiar una constante del usecase.

### Gateway

`pe.valentina.inventory.catalog.domain.model.category.gateways.CategoryRepository`:

| Operación                                                           | Retorno            | Notas                                    |
|---------------------------------------------------------------------|--------------------|------------------------------------------|
| `create(String name, String description, UUID parentCategoryId)`    | `Mono<Category>`   | La implementación genera el UUID v4.     |
| `findById(UUID id)`                                                 | `Mono<Category>`   |                                          |
| `findAll()`                                                         | `Flux<Category>`   |                                          |
| `findChildren(UUID parentCategoryId)`                               | `Flux<Category>`   | Solo los hijos **directos** y activos.   |
| `update(Category category)`                                         | `Mono<Category>`   |                                          |
| `delete(UUID id)`                                                   | `Mono<Void>`       |                                          |

- Cuando el registro no existe, `findById` devuelve un **`Mono` vacío**, y `update` y `delete` terminan con
  `CategoryNotFoundException` (ver ADR 0012).
- Si otra categoría activa con el mismo padre ya tiene ese nombre, `create` y `update` terminan con
  `DuplicateCategoryNameException` (ver ADR 0012).
- Si la llave foránea del padre falla (el padre se borró entre la validación y la escritura), el adaptador
  termina con `ParentCategoryNotFoundException`. El adaptador distingue ambas violaciones por el nombre de la
  restricción.

### API

Mismas convenciones que `UnitOfMeasure` (ADR 0011): respuesta estándar, validación del cuerpo y errores.

| Método | Ruta                                  | Uso                              | Éxito |
|--------|---------------------------------------|----------------------------------|-------|
| POST   | `/api/v1/categories`                  | Crear                            | 201   |
| GET    | `/api/v1/categories`                  | Listar                           | 200   |
| GET    | `/api/v1/categories/{id}`             | Buscar por id                    | 200   |
| GET    | `/api/v1/categories/{id}/children`    | Hijos directos y activos         | 200; 404 si `{id}` no existe |
| GET    | `/api/v1/categories/{id}/products`    | Productos directos (ADR 0017)    | 200; 404 si `{id}` no existe |
| PUT    | `/api/v1/categories/{id}`             | Actualizar (incluye mover)       | 200   |
| DELETE | `/api/v1/categories/{id}`             | Borrar                           | 200, con `data: null`; 404 si no existe |

- No hay búsqueda por nombre: `Category` no tiene código y no se pidió.
- El cuerpo de `POST` y `PUT` lleva `name` (obligatorio), `description` y `parentCategoryId` (opcionales).
  Un `PUT` sin `parentCategoryId` deja la categoría como raíz.

## Consecuencias

- Se agrega la clase base `ConflictException` (ADR 0012) para las reglas de la jerarquía que no son duplicados.
- Una categoría nunca se borra con hijos activos: hay que borrar o mover primero los hijos.
- Las reglas de la jerarquía hacen algunas consultas extra por operación (como mucho, una por nivel).
- Ampliar el máximo de niveles o agregar consultas sobre el árbol completo requerirá revisar este ADR.
