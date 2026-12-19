# 0013. Mockito como agente de Java en los tests

- Estado: Aceptada
- Fecha: 2026-12-09

## Contexto

Mockito necesita un agente de Java para simular clases. Si no se le indica uno, lo carga por su cuenta
mientras los tests ya están corriendo, y Java 21 avisa:

```
Mockito is currently self-attaching to enable the inline-mock-maker. This will no longer work in future releases of the JDK.
WARNING: Dynamic loading of agents will be disallowed by default in a future release
```

Hoy funciona, pero cuando una versión futura de Java bloquee esa carga los tests con Mockito fallarán.

## Decisión

En el **pom padre**, para todos los módulos:

- `maven-dependency-plugin` con el goal `properties`, que expone la ruta del jar como
  `${org.mockito:mockito-core:jar}`.
- `maven-surefire-plugin` con
  `<argLine>@{argLine} -javaagent:${org.mockito:mockito-core:jar} -Xshare:off</argLine>`:
  - `@{argLine}` conserva el agente de JaCoCo que define `prepare-agent` (ver ADR 0007).
  - `-javaagent` carga Mockito al arrancar la JVM de los tests, como indica su documentación.
  - `-Xshare:off` evita el aviso `Sharing is only supported for boot loader classes because bootstrap
    classpath has been appended`, que provoca el agente al agregar clases al arranque.

## Consecuencias

- Los tests ya no muestran los avisos de carga dinámica de agentes ni de Class Data Sharing.
- Todo módulo con tests debe tener `mockito-core` en su classpath de test (hoy llega por
  `spring-boot-starter-test` o `mockito-junit-jupiter`); si no, la propiedad no existe y la JVM de los
  tests no arranca.
- Con `-Xshare:off` la JVM de los tests arranca sin Class Data Sharing, algo más lenta, sin efecto práctico.
