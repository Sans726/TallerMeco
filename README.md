# TallerMeco

**Sistema web para administrar la operación de un taller mecánico.**

La aplicación combina una interfaz Vue con una API Spring Boot y una base de datos MariaDB. Este repositorio contiene el código, las migraciones, scripts de operación y documentación de diseño.

| Área | Tecnología |
|---|---|
| Interfaz | Vue 3 · TypeScript · Vite · Tailwind CSS |
| API y reglas de negocio | Java 21 · Spring Boot · Spring Security |
| Persistencia | MariaDB · Spring JDBC · Flyway |
| Entorno local documentado | NixOS/Linux · Podman |

> **Progreso:** consulta [el estado del proyecto](docs/estado-del-proyecto.md) para ver los entregables, su estado y la evidencia en el código. El estado describe lo implementado en el repositorio; no representa una certificación de producción.

## Avance del proyecto

| Módulo / entregable | Estado | Evidencia y siguiente hito |
|---|---|---|
| Inicio de sesión, sesiones y roles | ✅ Implementado | [Seguridad](backend/src/main/java/mx/tallermeco/config/SecurityConfig.java) · Mantener pruebas de permisos al ampliar flujos. |
| Gestión de clientes | ✅ Implementado | [Módulo de clientes](backend/src/main/java/mx/tallermeco/customer/) · Alta, ficha, edición, suspensión/reactivación, asociaciones, aislamiento por taller y páginas de 10. |
| Dirección por código postal | ✅ Implementado | [Autollenado postal](docs/direcciones-codigo-postal.md) · Estado, municipio y selección de colonia; consulta local sin API de pago. |
| Administración de talleres | ✅ Implementado y probado | [Gestión de talleres](backend/src/main/java/mx/tallermeco/workshop/management/) · Alta, edición, banner y alcance de recepción. |
| Vehículos y órdenes | 🟡 Base funcional | [API del taller](backend/src/main/java/mx/tallermeco/workshop/) · Completar y validar el recorrido hasta la entrega. |
| Inventario, pagos y reportes | 🟡 Base funcional | [Inventario](backend/src/main/java/mx/tallermeco/inventory/) · Validar los recorridos integrales con datos controlados. |
| Pruebas automatizadas | 🟡 41 pruebas Maven aprobadas en una ejecución aislada anterior | [Evidencia y pendientes manuales](docs/PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones) · No se repitieron para esta actualización documental. |
| Alta desde cero de la base | 🟡 Procedimiento incompleto | [Detalle y pendiente](docs/estado-del-proyecto.md#resumen-de-avance) · Registrar el baseline de Flyway en el proceso inicial. |

Consulta el [reporte detallado de avance](docs/estado-del-proyecto.md) para ver criterios, evidencias enlazadas, próximos pasos y diagramas. La [entrega UC-CV-02](docs/entrega-uc-cv-02.md) distingue pruebas ejecutadas y flujos legacy pendientes.

## Qué incluye

- Inicio de sesión con sesión de servidor, roles y protección CSRF.
- Registro, consulta, edición y fotografía de clientes.
- Autollenado de direcciones mexicanas por código postal, con catálogo local SEPOMEX.
- Asociación de clientes con talleres y datos de empresa.
- API y vistas para vehículos, órdenes de servicio, inventario y reportes.
- Registro de pagos, movimientos de inventario, auditoría e historial.
- Migraciones de base de datos versionadas y pruebas automatizadas para áreas de autenticación y clientes.

## Arquitectura

```mermaid
flowchart LR
    U[Personal del taller] --> V[Interfaz Vue]
    V --> F[Cliente API y facades de módulo]
    F --> S[API REST Spring Boot]
    S --> SEC[Sesión, CSRF y autorización]
    SEC --> B[Servicios de negocio]
    B --> P[Repositorios, JDBC y Store]
    P --> DB[(MariaDB)]
    M[Flyway] --> DB
```

El módulo de clientes muestra la separación **vista → componente → facade/API** en el frontend y **controller → service → repository → base de datos** en el backend. Otros módulos conservan acceso JDBC mediante `Store`; la tabla de progreso explica el alcance por área.

## Arranque en el entorno local preparado

Los scripts están preparados para el entorno Linux de Camerabox, que ya cuenta con dependencias locales de Maven y Vue, Podman y configuración privada en `.env`. Se requieren Java 21, Node.js/npm y Podman Compose.

Para iniciar el entorno preparado:

```sh
./scripts/app-start.sh
```

El script inicia MariaDB, compila la interfaz, aplica las migraciones pendientes de Flyway y levanta Spring Boot. Abre [http://127.0.0.1:8080/#/login](http://127.0.0.1:8080/#/login).

Si la base está vacía, la cuenta administrativa se crea cuando `ADMIN_INITIAL_PASSWORD` está configurada y tiene al menos 12 caracteres. El correo inicial es `cameraadmin@tallermeco.local`; la contraseña vive únicamente en `.env`. El primer taller se registra desde **Talleres**, con ADMIN. Si no existe empresa activa, el alta crea una usando la razón social.

### Preparar otra instalación

`scripts/db-init.py` crea una base nueva y aplica V1 directamente. El backend tiene `spring.flyway.baseline-on-migrate=false`; por ello, ese inicializador por sí solo no registra una línea base de Flyway. El repositorio todavía no incluye un procedimiento versionado de principio a fin para inicializar una base nueva y registrar su línea base. El [estado del proyecto](docs/estado-del-proyecto.md) marca este trabajo como pendiente para que no se confunda con el arranque del entorno ya preparado.

No ejecutes el inicializador contra una base existente: se detiene si detecta `tallermeco` y las modificaciones posteriores deben pasar por migraciones.

## Operación local

| Acción | Comando |
|---|---|
| Sincronizar acceso DB si cambió la IP del contenedor | `python scripts/db-sync-host.py` y, después de V7, `python scripts/db-grants-p2.py` |
| Comprobar MariaDB y la respuesta CSRF | `./scripts/db-check.sh` y `curl --fail http://127.0.0.1:8080/api/auth/csrf` |
| Guardar un respaldo SQL | `./scripts/db-backup.sh` |
| Detener la aplicación | `./scripts/app-stop.sh` |
| Detener MariaDB | `./scripts/db-stop.sh` |

La base persistente se guarda en `.local/mariadb`, y los respaldos SQL en `backups/`. Ambos directorios están excluidos de Git. El archivo `.env` también está excluido; nunca publiques credenciales ni respaldos.

## Desarrollo y verificación

Desde la raíz del repositorio:

```sh
npm --prefix frontend ci
npm --prefix frontend run build
node --test tests/auth-frontend.mjs tests/customer-validation.mjs
./scripts/test-auth-backend.sh
```

El script backend crea dos esquemas y usuarios temporales en MariaDB para integración y compatibilidad V5→V6→V7, ejecuta Maven y los elimina al finalizar. No reinicia la base real. El 5 de octubre de 2026 pasaron 30 pruebas backend y 14 frontend; también se compiló frontend/backend y se recorrieron los formularios en un entorno aislado. Véase [administración de clientes y talleres](docs/administracion-clientes-talleres.md).

## Datos y reglas importantes

- Las migraciones están en `backend/src/main/resources/db/migration/`. V1 crea el esquema; V2–V5 amplían movimientos, roles, clientes/talleres y perfil; V6 agrega identidad, reservas únicas de contactos, talleres y alcance de recepción.
- Las cantidades de movimientos de inventario tienen signo; los consumos y las devoluciones conservan sus costos y precios históricos.
- Pagos, movimientos de inventario, auditoría e historial son registros históricos protegidos contra cambios directos.
- El sistema no almacena datos de tarjetas.
- El modelo no define aún impuestos, descuentos ni una política de costeo. Véase [modelo de datos](docs/modelo.md).

## Mapa de documentación

- [Índice de documentación](docs/README.md)
- [Entrega UC-CV-02 en tablas](docs/entrega-uc-cv-02.md)
- [Diagramas HTML y SVG](docs/README.md#diagramas-técnicos)
- [Administración de clientes y talleres](docs/administracion-clientes-talleres.md)
- [Consulta de vehículos por VIN o placa](docs/entrega-uc-cv-03.md#consulta-de-vehículos-por-vin-y-placa)
- [Pruebas funcionales con datos ficticios](docs/PRUEBAS-DATOS-FICTICIOS.md)
- [Frontend](docs/FRONTEND.md) · [Backend](docs/BACKEND.md)
- [Estado y progreso](docs/estado-del-proyecto.md)
- [Modelo de datos y reglas](docs/modelo.md)
- [Alcance de Fase 2](docs/FASE%202%20%E2%80%94%20TallerMeco.md)
- [Modelo de clientes y talleres](docs/Astra%20%E2%80%94%20P2-02%20Modelo%20de%20clientes%20y%20talleres.md)
- [Diagramas del sistema](docs/diagrams/)

## UC-CV-03 — Estatus y vehículos

| Incremento | Estado |
|---|---|
| Clientes | Catálogo separado, suspensión/reactivación auditada, filtro por estatus y edición en modal |
| Vehículos | Consulta por VIN o placa, directorio paginado por taller y consulta personal según rol; VIN único y placas potencialmente repetidas |
| Flyway V7 | Canonicalización uppercase CURP/RFC; active → status_id; conservación de datos e historial |
| Documentación | [Entrega UC-CV-03](docs/entrega-uc-cv-03.md); [diagramas V7 y revisión pendiente](docs/README.md#diagramas-técnicos) |

La consulta reutiliza la relación vehículo → cliente → taller: un cliente puede estar vinculado a varios talleres. Consulta [funcionamiento y permisos](docs/entrega-uc-cv-03.md#consulta-de-vehículos-por-vin-y-placa) y [estado de pruebas](docs/PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones); quedan comprobaciones manuales pendientes.

## Entrega académica: flujo de reparación y cotización

En camerabox, ejecuta `python3 scripts/fixtures-orders-isolated.py` para iniciar la demostración local aislada. El proceso imprime la URL y la ruta privada de las credenciales temporales. Incluye recepción, asesor, técnico de diagnóstico, cliente y administración; conserva la base original y usa únicamente datos ficticios. Detener con Ctrl-C elimina su contenedor desechable.

El flujo permite editar el ingreso, adjuntar evidencia, asignar y entregar internamente, confirmar recepción, registrar diagnóstico privado y resumen comercial, elaborar cotizaciones con IVA, emitirlas de forma inmutable y descargar PDF con autorización para firma física. El correo del cliente queda conservado en la instantánea comercial; no se envía correo automáticamente.

Comprobación focalizada del PDF: `.local/apache-maven-3.9.11/bin/mvn -o -B -f backend/pom.xml -Dtest=QuotationPdfTest test`. Los PDF de revisión se generan en `backend/target/pdf-qa/`, fuera de Git.
