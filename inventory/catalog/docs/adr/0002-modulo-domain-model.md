# 0002. Módulo domain/model

- Estado: Aceptada
- Fecha: 2026-12-06

## Contexto

En arquitectura limpia el modelo de dominio no debe depender de frameworks ni de detalles de infraestructura.
`catalog` necesita un módulo que contenga ese modelo y los contratos que la infraestructura implementa.

## Decisión

- Módulo `domain/model`, `artifactId` `model`, paquete `pe.valentina.inventory.catalog.domain.model`.
- Contiene **solo records, enums, interfaces y excepciones**:
  - Los **records** representan las clases del dominio (por ejemplo, `UnitOfMeasure`).
  - Los **enums** son valores cerrados del dominio, sin lógica (por ejemplo, `ProductType`, ver ADR 0017).
  - Las **interfaces** son contratos (gateways) que se implementan en **otros módulos**.
  - Las **excepciones** del dominio, sin lógica (ver ADR 0012).
- Las interfaces de acceso a datos van en el subpaquete `gateways` de cada clase del dominio:
  `...domain.model.unitofmeasure.gateways.UnitOfMeasureRepository`.
- No tiene `module-info.java`.
- No declara dependencias propias. Solo hereda `reactor-core` del pom padre (ver ADR 0003).
- Se registra en el pom padre **antes** que los demás módulos, porque todos dependen de él.

## Consecuencias

- El modelo no conoce Spring, R2DBC ni ninguna otra tecnología de infraestructura.
- Al no tener lógica, el módulo queda excluido de la cobertura de código (ver ADR 0007).
- Toda lógica nueva debe ir en otro módulo; si `model` empieza a necesitar lógica, hay que revisar esta decisión.
