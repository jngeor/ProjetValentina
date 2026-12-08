# 0007. Cobertura de código con JaCoCo

- Estado: Aceptada
- Fecha: 2026-12-08

## Contexto

La regla del proyecto exige una cobertura de código del 90%, y lo que quede excluido se decide en conjunto.
Hay que definir cómo se mide, dónde se exige y qué se excluye.

## Decisión

### Medición

- Herramienta: **JaCoCo** (`jacoco-maven-plugin`), configurado en el pom padre de `catalog`.
  Su versión se declara en la propiedad `jacoco.version`, porque Spring Boot no la gestiona.
- Se exige **por módulo** (regla sobre el `BUNDLE` de cada módulo), no con un reporte agregado.
- Contadores: **LINE ≥ 90%** y **BRANCH ≥ 90%**.
- Corre en la fase `verify`: el reporte y la verificación hacen fallar el build (local y CI) si no se cumple.

### Exclusiones

Cada exclusión se decide en conjunto y se documenta con un comentario en el pom (o en el archivo donde se configure).

| Qué                     | Cómo                                                      | Motivo                                  |
|-------------------------|-----------------------------------------------------------|-----------------------------------------|
| Módulo `domain/model`   | `<jacoco.skip>true</jacoco.skip>` en su pom               | Solo records e interfaces, sin lógica.  |
| `AppServiceApplication` | `<excludes>` del plugin en el pom de `app-service`        | Solo arranque de la aplicación.         |
| `UseCaseConfig`         | `<excludes>` del plugin en el pom de `app-service`        | Solo declara los beans de los casos de uso (ver ADR 0010). Agregado el 2026-12-08. |
| Código generado por Lombok | `lombok.addLombokGeneratedAnnotation = true` en `lombok.config` (ver ADR 0008) | No es código escrito a mano. JaCoCo ignora lo marcado con `@lombok.Generated`. Agregado el 2026-12-08. |

- La exclusión es **solo de `domain/model`**, no de toda la carpeta `domain/`: un futuro módulo de casos de uso
  sí se mide.
- DTOs: se decide cuando aparezca el primero.
- Clases de configuración (`@Configuration`): se deciden una por una cuando aparezcan.

### Módulos sin tests

Sin datos de ejecución (`jacoco.exec`), JaCoCo omite la verificación en lugar de fallar, por lo que un módulo
con código y sin tests pasaría el build.

- El pom padre usa `maven-antrun-plugin` para crear un `jacoco.exec` vacío en la fase `process-test-classes`.
  Si el módulo tiene tests, el agente de JaCoCo escribe encima los datos reales.
- Esa ejecución se omite donde `jacoco.skip` es `true`. El pom padre define `jacoco.skip=false` por defecto.

## Consecuencias

- Un módulo con código y sin tests mide 0% y el build falla, salvo que esté excluido.
- Un módulo con todas sus clases excluidas (como `app-service` hoy) pasa la verificación.
- Las exclusiones solo se hacen con `jacoco.skip` o con los `<excludes>` del plugin, y siempre se documentan.
