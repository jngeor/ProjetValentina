# 0008. Lombok

- Estado: Aceptada
- Fecha: 2026-12-08

## Contexto

Los loggers (ver ADR 0009) y los futuros DTOs necesitan código repetitivo (declaración de loggers, getters,
constructores, builders). Se quiere evitar escribirlo a mano.

## Decisión

- Se usa **Lombok** en todo `catalog`.
- Se declara en el `<dependencies>` del **pom padre** con `<optional>true</optional>`, por lo que lo heredan
  **todos los módulos**, incluido `domain/model`. Su versión la gestiona el BOM de Spring Boot.
- Se registra en `annotationProcessorPaths` del `maven-compiler-plugin` en el pom padre.
- `lombok.config` en la raíz de `catalog`:
  - `config.stopBubbling = true`: la configuración no se mezcla con archivos de carpetas superiores.
  - `lombok.addLombokGeneratedAnnotation = true`: el código generado se marca con `@lombok.Generated`
    y JaCoCo lo excluye de la cobertura (ver ADR 0007).

## Consecuencias

- Lombok no viaja como dependencia transitiva a quien consuma los módulos (`optional`).
- Si se agregan otros procesadores de anotaciones, deben sumarse a `annotationProcessorPaths`,
  porque al declararlo Maven deja de descubrirlos solo.
- El código generado por Lombok no cuenta para la cobertura.
