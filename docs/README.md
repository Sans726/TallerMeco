# Documentación de TallerMeco

Esta carpeta reúne el estado vigente del trabajo, las decisiones del modelo y el alcance funcional de las fases del proyecto.

## Guía de lectura

| Documento | Para qué sirve |
|---|---|
| [Entrega UC-CV-03](entrega-uc-cv-03.md) | Estatus, consulta por VIN y placa, relaciones, permisos y migración V7. |
| [Pruebas funcionales con datos ficticios](PRUEBAS-DATOS-FICTICIOS.md) | Recorridos por rol y registro de pruebas automáticas y manuales pendientes. |
| [Frontend](FRONTEND.md) · [Backend](BACKEND.md) | Arquitectura, contratos y seguridad de cada capa. |
| [Entrega UC-CV-02 en tablas](entrega-uc-cv-02.md) | Funciones, archivos, pruebas ejecutadas, operación y límites comprobados. |
| [Administración de clientes y talleres](administracion-clientes-talleres.md) | Contratos, permisos, formatos, migración V6 y verificaciones del incremento. |
| [Estado del proyecto](estado-del-proyecto.md) | Reporte de avance por entregable, evidencia, pendientes y diagramas actuales. |
| [Direcciones por código postal](direcciones-codigo-postal.md) | Autollenado, catálogo SEPOMEX, API interna y mantenimiento. |
| [Modelo de datos](modelo.md) | Entidades, relaciones y reglas de integridad de inventario, pagos y reportes. |
| [Fase 2 — TallerMeco](FASE%202%20%E2%80%94%20TallerMeco.md) | Alcance, requisitos y decisiones de la fase de autenticación y clientes. Su lista de avance inicial se conserva como antecedente; el estado actual está en el reporte anterior. |
| [Modelo de clientes y talleres](Astra%20%E2%80%94%20P2-02%20Modelo%20de%20clientes%20y%20talleres.md) | Diseño del registro, duplicados, asociación multitaller y persistencia de clientes. |

## Diagramas técnicos

| Diagrama V7 del 8 de octubre de 2026 | HTML autónomo (abrir localmente) | SVG (vista en GitHub) |
|---|---|---|
| Arquitectura | [HTML](diagrams/architecture/architecture.html) | [SVG](diagrams/architecture/architecture.svg) |
| Autenticación y alcance | [HTML](diagrams/authentication/authentication.html) | [SVG](diagrams/authentication/authentication.svg) |
| Registro y administración de clientes | [HTML](diagrams/customer-registration/customer-registration.html) | [SVG](diagrams/customer-registration/customer-registration.svg) |
| Modelo de datos | [HTML](diagrams/data-model/data-model.html) | [SVG](diagrams/data-model/data-model.svg) |
| Catálogos y transiciones | [HTML](diagrams/status-catalogs/status-catalogs.html) | [SVG](diagrams/status-catalogs/status-catalogs.svg) |
| Registro y administración de vehículos | [HTML](diagrams/vehicle-registration/vehicle-registration.html) | [SVG](diagrams/vehicle-registration/vehicle-registration.svg) |
| Índice de diagramas | [HTML](diagrams/index.html) | Seis archivos SVG versionados |

Los HTML incluyen el diagrama y sus tablas sin librerías, fuentes ni scripts externos. GitHub muestra su código; descargarlos o clonar el repo permite abrirlos directamente en el navegador. Los SVG se previsualizan en GitHub.

**Revisión pendiente:** el diagrama de vehículos debe ampliar el flujo de consulta por VIN/placa para CLIENT y MECHANIC, y el de autenticación debe actualizar su descripción de esos roles y de la autorización de las consultas. El modelo de datos ya refleja `vehicle → customer → customer_workshop`; conviene aclarar que las órdenes no identifican un taller propio. El diagrama de clientes/talleres sigue describiendo las asociaciones existentes. En el diagrama de arquitectura también debe matizarse la afirmación de que ningún controlador contiene SQL: los controladores de identidad e inventario sí realizan consultas. Los diagramas HTML/SVG no se regeneraron en esta actualización; el contrato actual está en [UC-CV-03](entrega-uc-cv-03.md#consulta-de-vehículos-por-vin-y-placa).

Para conocer qué está cerrado y qué falta, usa el [reporte de avance](estado-del-proyecto.md). Para instrucciones de arranque, revisa el [README principal](../README.md).
