# 0003. Interfaces reactivas

- Estado: Aceptada
- Fecha: 2026-12-06

## Contexto

Hay que decidir si los contratos del dominio (gateways) son síncronos o reactivos.
Inicialmente `domain/model` iba a no tener ninguna dependencia (ver ADR 0002).

## Decisión

- Las interfaces devuelven tipos de **Project Reactor**:
  - `Mono<T>` para cero o un resultado.
  - `Flux<T>` para cero o más resultados.
  - `Mono<Void>` para operaciones sin resultado.
- `reactor-core` se declara en el `<dependencies>` del **pom padre** de `catalog`, por lo que lo heredan **todos los módulos**.
- Su versión la gestiona el BOM de Spring Boot; no se declara versión propia.

## Consecuencias

- `domain/model` deja de ser un módulo sin dependencias: depende de `reactor-core`. Es la única dependencia aceptada en el modelo.
- Todos los módulos (adaptadores, aplicación) trabajan con el mismo modelo reactivo de punta a punta.
- La versión de Reactor cambia junto con la versión de Spring Boot.
