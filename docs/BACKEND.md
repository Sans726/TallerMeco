# Backend de TallerMeco

> Auditoría histórica anterior a la entrega de reparación/cotización. Para roles, recepción, diagnóstico, IVA, PDF y validaciones actuales consultar [estado V10](estado-del-proyecto.md) y [registro de pruebas](PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones). Los pendientes de esta auditoría no equivalen al estado actual.

Auditoría del 3 de noviembre de 2026, base Git `0b0536b`. Complementa [Frontend](FRONTEND.md) y [Auditoría del orquestador](AUDITORIA-ORQUESTADOR.md). En la auditoría inicial no se ejecutaron pruebas contra MariaDB ni migraciones; la [guía de pruebas](PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones) recoge la ejecución aislada posterior y las verificaciones manuales pendientes.

## Plataforma y arquitectura real

Monolito Spring Boot 3.5.16, Java 21, Maven y Spring MVC. El [POM](../backend/pom.xml) declara starters Web, Security, JDBC, Validation, Mail y Test, Spring Security Test, Flyway Core/MySQL y driver MariaDB. No declara JPA, Hibernate, WebFlux, Actuator, OpenAPI ni Testcontainers. El BOM de Spring Boot gestiona las versiones de dependencias; no debe asumirse la versión de la documentación web como versión instalada.

Persistencia mediante `JdbcTemplate`: repositorios específicos en dominios recientes y un helper [Store](../backend/src/main/java/mx/tallermeco/shared/Store.java) con mapas en áreas anteriores. Los controladores de inventario e identidad todavía contienen consultas y algunas transacciones. Por ello la separación controller–service–repository está implementada de manera desigual; no es una arquitectura hexagonal completa.

```mermaid
flowchart TD
    HTTP[HTTP /api] --> SEC[SecurityFilterChain y GuardFilter]
    SEC --> C[Controladores MVC]
    C --> S[Servicios de dominio]
    S --> R[Repositorios JDBC y Store]
    C -. consultas heredadas .-> R
    R --> DB[(MariaDB)]
    S --> A[Audit]
    A --> R
    F[Flyway con usuario owner] --> DB
```

## Estructura de paquetes

Raíz: [mx.tallermeco](../backend/src/main/java/mx/tallermeco/).

| Paquete | Responsabilidades reales |
| --- | --- |
| `config` | Seguridad y bootstrap administrativo condicionado a configuración |
| `identity` | Actor actual, registro/login integrado, personal, perfil, fotos y recuperación |
| `customer` | Controller, service, DTO, modelo, repositorio y fotos con contexto de taller |
| `vehicle` | Directorio administrativo, autos personales/asignados, validación y repositorio |
| `workshop` | Órdenes, presupuesto, asignaciones, trabajos, estados y pagos |
| `workshop.management` | Talleres, empresas, alcance de recepción, banners y repositorio |
| `status` | Catálogos independientes de clientes y vehículos, reglas de edición y uso |
| `inventory` | Piezas y movimientos de inventario |
| `reporting` | Dashboard, reportes y lectura de auditoría |
| `address` | Catálogo postal local y consulta por código postal |
| `shared` | Store, Audit, InputRules, errores e imágenes seguras |

Recursos: [application.properties](../backend/src/main/resources/application.properties), [migraciones](../backend/src/main/resources/db/migration/), catálogo postal comprimido y estáticos generados, estos últimos ignorados en Git. Pruebas Java: [src/test/java](../backend/src/test/java/).

## Contratos REST y permisos

Resumen de familias inspeccionadas, no especificación OpenAPI generada. Los permisos se combinan entre filtro HTTP y servicios. Un permiso de rol no concede acceso a todos los identificadores.

| Familia | Operaciones observadas | Control relevante |
| --- | --- | --- |
| `/api/auth` | GET csrf/me; POST login/register/forgot/reset/logout | Endpoints públicos explícitos; CSRF también para login y logout; me autenticado |
| `/api/account` | PUT perfil; POST password; GET/POST/DELETE photo | Usuario actual obtenido mediante Actor |
| `/api/employees` | GET/POST; PUT `/{userId}/access` | ADMIN; cambio de acceso incrementa versión |
| `/api/customers` | GET lista/unassigned/por ID; POST alta/initial-workshop; PUT edición; PATCH status; asociaciones y fotos | ADMIN/RECEPTIONIST; unassigned e initial-workshop son ADMIN; alcance por taller |
| `/api/vehicles` | GET lista/por ID, POST alta, PUT edición, PATCH status; `query` busca VIN, placa, marca o modelo | ADMIN/RECEPTIONIST; taller, cliente operativo y versión |
| `/api/self/vehicles` | GET lista con `query` opcional por VIN/placa, GET workshops, POST alta | CLIENT consulta propios; MECHANIC, asignados; talleres y alta solo CLIENT |
| `/api/workshops` | GET lista/ID/companies; POST/PUT; access-users, users y banner | Lecturas específicas para ADMIN/RECEPTIONIST; administración ADMIN y checks de servicio |
| `/api/statuses/{kind}` | GET/POST, PUT/DELETE por ID | GET ADMIN/RECEPTIONIST; escrituras ADMIN; kind limitado a customers/vehicles |
| `/api/orders` | GET lista/detalle; POST creación/assignments/status/works/payments; PUT quote y cambios de works | ADMIN administra; MECHANIC asignado tiene cambios limitados; CLIENT lee sus órdenes |
| `/api/parts`, `/api/inventory/movements` | GET/POST y PUT piezas; GET/POST movimientos | Servicios distinguen ADMIN, MECHANIC y rechazo de CLIENT |
| `/api/dashboard`, `/api/reports`, `/api/audit` | GET | Dashboard por alcance; reportes/auditoría ADMIN |
| `/api/addresses/postal-codes/**` | GET | ADMIN/RECEPTIONIST |

Clientes y vehículos paginan con máximo diez; validan ordenamiento mediante allowlists. Clientes responde `items`, `page`, `pageSize`, `totalItems`, `totalPages`. Órdenes y piezas conservan listas limitadas a 500; auditoría y movimientos, a 300. Reportes admite un periodo de hasta dos años y no pagina todas sus filas.

Las respuestas conservan mapas y DTO según dominio. Creaciones devuelven normalmente cuerpo con ID o representación bajo el estado por defecto del controlador; no se debe documentar `201 Location` como convención ya implementada. Logout usa 204. El frontend acepta respuestas vacías de otros endpoints sin exigir siempre 204.

## Validación y errores

Identidad, órdenes e inventario usan records DTO con Jakarta Validation y `@Valid`. Clientes, talleres, vehículos y estatus incorporan validaciones manuales en servicios; la ausencia de `@Valid` en algunos controllers no implica ausencia de validación. [InputRules](../backend/src/main/java/mx/tallermeco/shared/InputRules.java) y [VehicleRules](../backend/src/main/java/mx/tallermeco/vehicle/VehicleRules.java) comprueban formato, longitudes, fechas y normalización de dominio. V7 conserva CURP/RFC y VIN en mayúsculas. Contactos tienen reglas de unicidad y reserva en base.

[Errors](../backend/src/main/java/mx/tallermeco/shared/Errors.java) centraliza errores MVC:

| Caso | Respuesta implementada |
| --- | --- |
| `FieldValidationException` | 400 con `message` y `fields` |
| Jakarta Validation / JSON ilegible / argumentos inválidos | 400 con mensajes públicos; ciertos formatos incluyen fields |
| Restricción de integridad / concurrencia | 409, sin copiar SQL |
| `AccessDeniedException` | 403 |
| Imagen sobre límite multipart | 413 |
| `ResponseStatusException` | Estado y razón controlada por el código |
| Filtro de seguridad | 401/403 JSON; exceso de intentos 429 |

No hay `ProblemDetail` uniforme implementado. `server.error.include-message=never` reduce exposición en errores por defecto. No se verificaron todas las excepciones no contempladas ni logs reales. Revisar payloads nulos o parciales en endpoints con DTO manuales para evitar errores 500; es un pendiente de robustez, no una explotación demostrada.

## Spring Security, autenticación y sesiones

[SecurityConfig](../backend/src/main/java/mx/tallermeco/config/SecurityConfig.java) define `SecurityFilterChain` y `UserDetailsService` JDBC. Las contraseñas usan `Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()`. Registro público asigna CLIENT; la creación de personal admite ADMIN/RECEPTIONIST/MECHANIC y se exige ADMIN en el controlador.

Se usa sesión servidor, no JWT. Login cambia el ID de sesión, guarda `credentialVersion` y registra auditoría. `GuardFilter` compara en cada petición autenticada estado habilitado, versión y conjunto de roles de la base con la sesión: invalida credenciales almacenadas si cambian. Logout invalida sesión y borra JSESSIONID.

Configuración declarada: timeout 30 minutos, HttpOnly habilitado, SameSite=Lax, Secure condicionado a `COOKIE_SECURE` con valor por defecto falso, bind por defecto `127.0.0.1`. No se leyó `.env`; por ello el valor efectivo y las cookies HTTP no están comprobados. Exponer el sistema por HTTP fuera de localhost con ese valor por defecto sería un riesgo alto y requiere HTTPS y configuración Secure.

CSRF permanece activo con repositorio de sesión por defecto; `/auth/csrf` entrega token y nombre de cabecera. No se encontró una desactivación de CSRF ni una política CORS con comodín. La [documentación oficial de Spring Security](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) explica esta protección predeterminada; su edición web actual no prueba la versión de bibliotecas del proyecto.

La CSP configurada incluye `default-src 'self'`, `script-src 'self'`, `connect-src 'self'`, `frame-ancestors 'none'` y `form-action 'self'`. Estilos permiten `'unsafe-inline'`; es una concesión de endurecimiento, no XSS confirmado.

El patrón residual `/api/**` permite ADMIN, MECHANIC y CLIENT y confía en controles del servicio. Las rutas no API restantes tienen `permitAll`. Esto permite servir la SPA, pero obliga a revisar nuevos endpoints para que no hereden acceso más amplio que el esperado.

## Autorización por recurso y SQL

[WorkshopAccess](../backend/src/main/java/mx/tallermeco/workshop/management/WorkshopAccess.java) limita operaciones a ADMIN/RECEPTIONIST y comprueba taller, usuario y actividad. Clientes y vehículos consultan mediante joins a asociaciones activas; las fotos también verifican alcance antes de servir archivos. Los errores por recursos ajenos se presentan como 404 en los casos revisados.

[WorkshopService](../backend/src/main/java/mx/tallermeco/workshop/WorkshopService.java) limita órdenes de CLIENT a su customer y de MECHANIC a asignaciones. Mutaciones sensibles añaden `actor.admin()`, estado y versión. El detalle elimina costos directos para no administradores y datos de actor del historial para CLIENT.

`Store` y los repositorios usan placeholders y argumentos JDBC para valores. Los fragmentos dinámicos observados no prueban inyección: columnas de orden provienen de switch/allowlist, tablas de estatus de un enum cerrado y el scope concatena identificadores numéricos obtenidos del actor. Mantener estas fronteras; no permitir identificadores SQL arbitrarios.

## Contraseñas, recuperación y archivos

[IdentityService](../backend/src/main/java/mx/tallermeco/identity/IdentityService.java) genera 32 bytes aleatorios para recuperación; guarda SHA-256 del token, caducidad de 30 minutos y marca uso. Reset bloquea registros y aumenta la versión de credenciales. Cambio de contraseña comprueba la actual e invalida tokens pendientes. DTO de contraseñas nuevas exige entre 12 y 128 caracteres.

Forgot devuelve una respuesta pública genérica, pero la rama de cuenta existente guarda/envía correo y la inexistente retorna antes: diferencias temporales o errores de correo podrían permitir enumeración. No se midió ni explotó este riesgo. El modo por defecto `local` guarda enlaces en un outbox con permisos restrictivos establecidos por el código; no se abrió ese directorio ni se generó un mensaje.

[SafeImageStorage](../backend/src/main/java/mx/tallermeco/shared/SafeImageStorage.java), usado para clientes y banners, valida contenido PNG/JPEG real, hasta 15 MB, 40 millones de píxeles y lados hasta 12000. Reencodea, genera UUID, evita nombres originales y restringe rutas. La foto de perfil tiene implementación independiente con máximo 16 megapíxeles, redimensionamiento a 1024 y salida PNG. Los servicios coordinan eliminación/rollback mediante callbacks transaccionales. Las imágenes no se publican como rutas estáticas sin control.

Los límites de imagen son positivos; procesar simultáneamente imágenes de decenas de megapíxeles sigue consumiendo memoria. No se midieron concurrencia ni capacidad, por lo que se registra como riesgo potencial medio de disponibilidad.

## MariaDB, Flyway y transacciones

MariaDB está declarada como imagen `12.3.2` en [Compose](../infrastructure/podman/compose.yaml), con puerto ligado a localhost y volumen `.local/mariadb`. No se comprobó imagen descargada, versión real del servidor, estado de contenedor ni grants efectivos.

| Migración | Contenido observado |
| --- | --- |
| V1 | Esquema core, identidad, órdenes, inventario, pagos, auditoría, constraints y triggers históricos |
| V2 | Devoluciones de movimientos |
| V3 | Rol de recepción |
| V4 | Modelo de clientes y talleres |
| V5 | Perfil de cuenta |
| V6 | Administración de clientes/talleres, contactos únicos, alcance de recepción |
| V7 | Catálogos de estatus, evolución de vehículos y canonicalización de identificadores |

La aplicación usa usuario DB de operación; Flyway tiene usuario owner separado mediante variables externas. `baseline-on-migrate=false`. [db-init.py](../scripts/db-init.py) aplica V1 directamente sin registrar por sí solo historial Flyway: la instalación desde cero tiene un hueco ya reconocido en [README](../README.md). No corregirlo ejecutando migraciones sobre una base existente.

Los servicios usan `@Transactional`, bloqueos `FOR UPDATE`, comparación manual de versión, `BigDecimal`, constraints únicos/FK/CHECK y auditoría. Los registros históricos tienen triggers contra UPDATE/DELETE. Estos controles existen en fuentes; su aplicación actual en la base no fue verificada. Transacciones y archivos usan compensación, no una transacción distribuida. SMTP se invoca dentro de la transacción de recuperación: conviene separar el envío durable si el requisito de fiabilidad lo exige.

[ReportController](../backend/src/main/java/mx/tallermeco/reporting/ReportController.java) calcula totales con una consulta adicional por orden y admite conjuntos amplios de resultados. Esto es deuda observable de consultas; no se midió una degradación. El dashboard parte de una lista de hasta 500 órdenes: sus conteos pueden ser parciales al superar ese límite.

## Pruebas y herramientas

Java observado: OpenJDK 21.0.12.1; Maven local 3.9.11. No hay Maven Wrapper versionado ni `mvn` disponible en PATH. La herramienta local y caché permiten compilar offline en esta máquina, sin demostrar reproducibilidad desde una máquina vacía.

Pruebas disponibles: InputRulesTest, VehicleRulesTest, VehicleLookupTest, SafeImageStorageTest, CustomerRepositoryIntegrationTest, MigrationCompatibilityTest, AuthenticationIntegrationTest, CustomerAdministrationIntegrationTest y StatusVehicleIntegrationTest. Integración usa MariaDB y variables de prueba; los scripts auxiliares crean/eliminan esquemas y usuarios. Durante la auditoría inicial **no se ejecutaron** `scripts/test-auth-backend.sh`, tests Python de BD/API ni `spring-boot:run` porque implicaban servicios o datos. Posteriormente se ejecutó una suite Maven en MariaDB desechable, con el resultado registrado en la [guía de pruebas](PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones).

Comando ejecutado desde raíz, sin red:

```sh
.local/apache-maven-3.9.11/bin/mvn -o -B -f backend/pom.xml -Dtest=InputRulesTest,VehicleRulesTest,SafeImageStorageTest test
```

Resultado: BUILD SUCCESS, 16 pruebas, 0 fallos/errores/omitidas. Este primer pase reutilizó clases existentes. Para comprobar fuentes actuales se copió POM y `src/` a `/tmp/tallermeco-auditoria-20261103/backend`, excluyendo estáticos generados, y se repitió allí:

```sh
.local/apache-maven-3.9.11/bin/mvn -o -B -f /tmp/tallermeco-auditoria-20261103/backend/pom.xml -Dtest=InputRulesTest,VehicleRulesTest,SafeImageStorageTest test
```

La segunda ejecución compiló 51 fuentes de producción y 8 fuentes de prueba con release 21. Pasaron 11 pruebas InputRules, 3 VehicleRules y 2 SafeImageStorage: 16 totales. No arrancó contexto Spring ni aplicó migraciones. Los informes Surefire de esta ejecución están temporalmente en `/tmp/tallermeco-auditoria-20261103/backend/target/surefire-reports/`.

## Riesgos y próximos pasos

| Prioridad | Estado | Acción recomendada |
| --- | --- | --- |
| 1 | Parcial | La integración anterior comprobó migraciones y casos de permisos en MariaDB aislada; quedan pendientes los recorridos manuales indicados en la guía y la verificación de cookies del despliegue. |
| 1 | Riesgo potencial alto si se expone externamente | Exigir TLS y Secure; comprobar bind, proxy y configuración efectiva sin divulgar secretos. |
| 2 | Riesgo potencial medio | Revisar autorización residual de `/api/**`, límites de intentos por IP/instancia y consumo concurrente de imágenes. |
| 2 | No verificado | Obtener árbol de dependencias y SCA actualizado del BOM, transitorias e imagen; revisar grants efectivos sin ejecutar scripts correctivos sobre la base real. |
| 2 | Inconsistencia operativa confirmada | Diseñar y probar instalación limpia y baseline de Flyway en una base desechable. |
| 3 | Deuda técnica observada | Reducir SQL en controllers, documentar contratos y errores, revisar nulos, paginar reportes y medir consultas. |

La [guía local Java/Spring](../spec/Skills/skills.md) recomienda DTO, constructor injection, validación, privilegio mínimo, transacciones y evidencia. No todas sus alternativas (JPA, Testcontainers, Actuator, outbox, ProblemDetail) están implementadas ni son requisitos automáticos de este proyecto.
