# 0001. Nombres de módulos y paquetes

- Estado: Aceptada
- Fecha: 2026-12-06

## Contexto

`catalog` es el primer microservicio de `inventory/` (ver el ADR 0001 de la raíz del repositorio).
Es un proyecto Maven multimódulo con arquitectura limpia, y necesita una convención de nombres
para sus coordenadas Maven, módulos y paquetes Java.

## Decisión

### Coordenadas Maven

- `groupId`: `pe.valentina.inventory.catalog`, igual para el pom padre y todos los módulos.
- `artifactId` del pom padre: `catalog`.
- Los módulos usan **nombres simples**, sin prefijo: `model`, `r2dbc-postgresql`, `app-service`.

### Ubicación de los módulos

Los módulos se agrupan en carpetas por capa:

| Carpeta                          | Contenido                          | Ejemplo                                         |
|----------------------------------|------------------------------------|-------------------------------------------------|
| `domain/`                        | Modelo de dominio                  | `domain/model`                                  |
| `infrastructure/driven-adapters/`| Adaptadores de salida              | `infrastructure/driven-adapters/r2dbc-postgresql` |
| `infrastructure/entry-points/`   | Puntos de entrada                  | `infrastructure/entry-points/reactive-web`      |
| `applications/`                  | Aplicaciones ejecutables           | `applications/app-service`                      |

### Paquetes

- Paquete base: `pe.valentina.inventory.catalog`.
- El paquete de cada módulo es el paquete base más su ruta de carpetas, en minúsculas y sin guiones:
  - `domain/model` → `pe.valentina.inventory.catalog.domain.model`
  - `infrastructure/driven-adapters/r2dbc-postgresql` → `pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql`
- Cada clase del dominio tiene **su propio paquete**, que agrupa todo lo relacionado con ella en cada módulo.
  Por ejemplo, para `UnitOfMeasure`:
  - `...domain.model.unitofmeasure`
  - `...infrastructure.drivenadapters.r2dbcpostgresql.unitofmeasure`

## Consecuencias

- Las coordenadas y los paquetes de un módulo nuevo se deducen de su ubicación, sin decisiones adicionales.
- Los nombres simples de los módulos solo son únicos dentro de `catalog`; el `groupId` los distingue de los módulos de otros microservicios.
