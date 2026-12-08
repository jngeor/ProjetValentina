# 0009. Logging

- Estado: Aceptada
- Fecha: 2026-12-08

## Contexto

Se necesitan logs básicos para ver qué pasa en la aplicación. En el futuro se usará Grafana (o similar)
para consultarlos, así que el formato debe ser fácil de procesar.

## Decisión

### Herramienta

- SLF4J con Logback, que ya trae Spring Boot.
- El logger se declara con `@Slf4j` de Lombok (ver ADR 0008).

### Dónde se loguea

- **Solo en los adaptadores**. El dominio no tiene lógica (ver ADR 0002) y no loguea.

### Qué se loguea y con qué nivel

| Nivel   | Qué                                                                                        |
|---------|--------------------------------------------------------------------------------------------|
| `INFO`  | Cambios de estado: crear, actualizar y borrar, con `id` y `code`.                          |
| `DEBUG` | Lecturas (`findById`, `findByCode`, `findAll`).                                            |
| `WARN`  | Operaciones sobre algo que no existe, por ejemplo `update` o `delete` de un `id` inexistente. |
| `ERROR` | No se usa en los adaptadores: los errores se registran una sola vez, donde se manejan (el futuro punto de entrada), para no duplicarlos. |

### Cómo se loguea en código reactivo

- Con operadores de Reactor (`doOnNext`, `doOnSubscribe`, `switchIfEmpty`, ...) y mensajes con parámetros `{}`.
- Sin el operador `.log()` de Reactor, porque registra cada señal interna.
- Sin `if (log.isDebugEnabled())`, para no agregar ramas. Solo se usa un `if` cuando el propio dato decide el nivel
  (por ejemplo, `delete` loguea `INFO` si desactivó un registro y `WARN` si no).

### Formato y niveles

En `application.yaml` de `app-service` (ver ADR 0005):

- Salida en consola en **JSON estructurado**, formato **logstash** (`logging.structured.format.console: logstash`).
- Nivel `INFO` para la raíz y para `pe.valentina`. `DEBUG` se activa por variable de entorno cuando haga falta
  (`LOGGING_LEVEL_PE_VALENTINA=DEBUG`).

### Fuera de alcance por ahora

- Id de correlación o traceId (llegará con la observabilidad, junto a Grafana).
- Archivos de log y appenders adicionales.

## Consecuencias

- Los logs de la aplicación se pueden enviar a Grafana/Loki sin parsers.
- Los tests de los módulos librería muestran los logs en texto plano, porque no leen `application.yaml`.
- Cada operación con logs `WARN`/`INFO` condicionados necesita tests para ambos casos (cobertura de ramas).
