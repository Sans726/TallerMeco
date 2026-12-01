# Modelo de datos — V1–V10

Actualizado al 1 de diciembre de 2026. Las secciones V6/V7 conservan el detalle de esos incrementos; V8–V10 incorporan reparación y cotización.

```mermaid
erDiagram
    APP_USER ||--o{ USER_ROLE : tiene
    ROLE ||--o{ USER_ROLE : asignado
    COMPANY ||--o{ WORKSHOP : agrupa
    APP_USER ||--o{ USER_WORKSHOP : alcance
    WORKSHOP ||--o{ USER_WORKSHOP : autoriza
    CUSTOMER ||--o{ CUSTOMER_WORKSHOP : asociado
    WORKSHOP ||--o{ CUSTOMER_WORKSHOP : atiende
    CUSTOMER ||--o{ CUSTOMER_CONTACT : reserva
    APP_USER ||--o| CUSTOMER : acceso
    APP_USER ||--o| EMPLOYEE : acceso
    APP_USER ||--o{ PASSWORD_RESET_TOKEN : recupera
    CUSTOMER_STATUS ||--o{ CUSTOMER : determina
    VEHICLE_STATUS ||--o{ VEHICLE : determina
    CUSTOMER ||--o{ VEHICLE : posee
    CUSTOMER ||--o{ SERVICE_ORDER : solicita
    VEHICLE ||--o{ SERVICE_ORDER : recibe
    WORKSHOP ||--o{ SERVICE_ORDER : pertenece
    WORKSHOP ||--o{ ORDER_FOLIO_COUNTER : consecutivo_anual
    SERVICE_ORDER ||--o{ ORDER_PHOTO : evidencia
    SERVICE_ORDER ||--o{ ORDER_EVENT : actividad_interna
    SERVICE_ORDER ||--o{ QUOTATION : cotiza
    QUOTATION ||--o{ QUOTATION_ITEM : contiene
    SERVICE_ORDER ||--o{ ORDER_ASSIGNMENT : asigna
    EMPLOYEE ||--o{ ORDER_ASSIGNMENT : participa
    ORDER_ASSIGNMENT ||--o{ WORK_ENTRY : realiza
    SERVICE_ORDER ||--o{ INVENTORY_MOVEMENT : consume_o_devuelve
    PART ||--o{ INVENTORY_MOVEMENT : registra
    SERVICE_ORDER ||--o{ PAYMENT : cobra_o_reembolsa
    SERVICE_ORDER ||--o{ ORDER_STATUS_HISTORY : cambia
    APP_USER ||--o{ AUDIT_EVENT : realiza
```

Las claves foráneas impiden registros huérfanos. Ninguna relación borra el historial en cascada.

El backend usa transacciones para cambiar estados junto con su historial, consumir piezas junto con el trabajo y registrar correcciones junto con la auditoría. Los permisos SQL son una segunda barrera; los permisos por cliente/empleado se aplican en Spring Security y servicios.

Reportes económicos: sumar trabajos no cancelados y movimientos CONSUMPTION/RETURN usando su cantidad firmada invertida, costo unitario y precio unitario históricos. Sumar pagos menos reembolsos por separado para evitar multiplicar importes mediante joins entre colecciones. La fecha de cierre define servicios terminados; la fecha del pago define cobros del período. No confundir ambos.

Las cotizaciones ya calculan subtotal, IVA y total con redondeo monetario. Permanecen fuera del alcance los descuentos, la política contable completa de costeo y la facturación fiscal. Los totales operativos no equivalen a contabilidad fiscal.

## Incremento de clientes y talleres

| Entidad / regla | Estado V6 |
|---|---|
| customer | Identidad separada, CURP/RFC, nacimiento, tres teléfonos y dirección; edad derivada. |
| workshop | Razón social, RFC, contacto, dirección completa, banner y versión. |
| customer_workshop | Relación N:M con estado propio; reasignación sin borrar historial. |
| user_workshop | Alcance explícito por taller para recepción, administrado por ADMIN. |
| customer_contact | Reserva global de emails/teléfonos; PK kind+value, FK customer; triggers. |
| Duplicados | CURP/RFC/celular, nombre+nacimiento, contactos cruzados y talleres únicos. |
| Migraciones | V1–V5 intactas; V6 probada sobre V5 existente y aplicada al entorno local. |
| Datos históricos | Se conservan; identidad/dirección desconocidas siguen NULL hasta completarse. |

[Contratos y permisos](administracion-clientes-talleres.md) · [Diagrama HTML](diagrams/data-model/data-model.html) · [SVG](diagrams/data-model/data-model.svg)

## Incremento V7: catálogos y vehículos

| Entidad | Fuente de verdad / relación |
|---|---|
| customer_status | Catálogo independiente; code único; description; allows_operations; system; version |
| customer | FK status_id reemplaza active; CURP/RFC uppercase; email lowercase |
| vehicle_status | Catálogo independiente del de clientes; ACTIVE/SUSPENDED protegidos; sin IN_SERVICE |
| vehicle | FK status_id reemplaza active; color y odometer_km; VIN uppercase UNIQUE; placa no UNIQUE |
| Scope vehículo | vehicle → customer → customer_workshop activo; no vehicle_workshop |
| En servicio | EXISTS de órdenes abiertas; no se persiste como estado del vehículo |
| Datos desconocidos | NULL históricos preservados; escrituras modernas exigen campos automotrices completos |

Contratos y verificación en [UC-CV-03](entrega-uc-cv-03.md). El resumen V6 anterior se conserva como antecedente.


## Incrementos V8–V10: reparación y cotización

| Entidad / regla | Implementación |
|---|---|
| service_order | Taller, cliente, vehículo y folio persistentes; taller/folio/propiedad inmutables. Histórico ambiguo conserva taller nulo y acceso exclusivo ADMIN. |
| order_folio_counter | Contador por taller/año transaccional; formato TM-001-2026-000001. |
| employee / user_workshop | Capacidad explícita diagnosis_enabled para MECHANIC; personal y órdenes sujetos a pertenencia/asignación. SERVICE_ADVISOR conserva rol independiente. |
| Recepción | Kilometraje, tipo, gato, refacción, desperfectos y descripción; placas reutilizadas de vehicle. created_by y received_at automáticos. delivered_at solo al entregar al cliente; closed_at conserva compatibilidad con cierres/cancelaciones. Inventarios históricos desconocidos quedan nulos. |
| order_photo / order_event | Evidencia autorizada y actividad interna auditada; carga inicial de fotos junto con la orden en transacción. |
| Responsable / entrega | primary_employee_id, handoff_state, actores y tiempos de entrega/aceptación. Diagnóstico interno separado de commercial_summary. |
| quotation / quotation_item | Partidas, subtotal, IVA, total y vigencia; borrador versionado editable. Emisión conserva instantánea comercial y bytes PDF; triggers protegen emisión y partidas contra modificación/borrado. |
| PDF y cliente | Incluye correo del cliente, autorización y firmas físicas, sin firma electrónica. Cliente solo accede a sus cotizaciones emitidas; sin diagnóstico ni borradores. |

Migraciones: [V8](../backend/src/main/resources/db/migration/V8__order_foundations.sql), [V9](../backend/src/main/resources/db/migration/V9__repair_workflow_and_quotations.sql) y [V10](../backend/src/main/resources/db/migration/V10__reception_inventory_and_delivery.sql). No se modificaron las migraciones históricas.
