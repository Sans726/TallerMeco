# Auditoría integral y del orquestador de TallerMeco

Fecha: 3 de noviembre de 2026. Repositorio: `/home/sunburn/Projects/TallerMeco`. Base Git: `0b0536b` (`feat: implement UC-CV-03 status catalogs and scoped vehicle administration`). Alcance: revisión estática, inventario, prueba inocua de delegación, compilación y pruebas sin servicios ni datos reales. Documentos complementarios: [Frontend](FRONTEND.md), [Backend](BACKEND.md).

## Resumen ejecutivo

TallerMeco contiene una SPA Vue/TypeScript y un monolito Java/Spring Boot con JDBC, MariaDB y Flyway. La documentación de orquestación tiene entradas y referencias coherentes, alcance acotado y reglas explícitas contra resultados inventados. **Es un contrato de instrucciones, no un motor de agentes implementado por el repositorio.**

La sesión sí dispone de herramientas de subagentes: se creó `/root/prueba_lectura`, recibió una tarea de lectura y devolvió resultados; respondió además al identificador `AUDIT-20261103-ACK`. Esto demuestra comunicación efectiva en el entorno actual. No existen definiciones locales de agentes frontend/backend/seguridad/QA en los directorios inspeccionados. Los nombres de las guías en YAML no las registran como skills de Codex.

Los recursos locales permiten compilar el código actual y ejecutar pruebas unitarias: frontend compiló y pasaron tres archivos de pruebas Node; una copia limpia del backend compiló 51 fuentes de producción y 8 de pruebas, con 16 pruebas aprobadas. No se iniciaron servicios, aplicaron migraciones ni conectaron bases reales. No se confirmó la versión preliminar de Codex CLI: `codex` no está en PATH en este shell.

Hay controles de seguridad implementados: sesión servidor, CSRF, contraseñas adaptativas, revocación por versión/roles, alcance por objeto/taller, consultas parametrizadas, validación de imágenes y restricciones SQL. Quedan riesgos potenciales y controles de despliegue sin verificar. No se demostró una vulnerabilidad crítica o alta explotable; la falta de explotación no equivale a ausencia de vulnerabilidades.

## SPEC proporcional y criterios de aceptación

| Campo | Decisión aplicada |
| --- | --- |
| Solicitud | Auditar arquitectura, recursos, orquestación, comunicación y seguridad; documentar frontend y backend por separado |
| Tipo | Análisis, verificación segura y documentación |
| Entregables | Únicamente tres nuevos Markdown dentro de docs |
| Incluido | Código/configuración versionada pertinente, guías, inventario de herramientas, pruebas sin BD y evidencias de comunicación |
| Excluido | Cambios funcionales, instalación, registro de agentes/skills, servicios, migraciones, commits y pushes |
| Supuesto | El código y configuración describen intención; no prueban estado de una instancia desplegada |
| Restricciones | Preservar trabajo previo y archivos sin seguimiento; no leer credenciales ni alterar permisos o datos |
| Guías | AGENTS raíz y spec/Agents; orquestador §§1–11; skills Java §§3–11 y 13; guías Vue de arquitectura, validación y seguridad |
| Aceptación | Tres documentos existentes, rutas verificadas, afirmaciones vinculadas al código o ejecución y diff limitado al alcance |

| ID | Criterio verificable | Evidencia |
| --- | --- | --- |
| REQ-01 | Inventariar estructura, dependencias, recursos y estado Git | Inventario y tabla de entorno de este documento |
| REQ-02 | Separar declaraciones, disponibilidad e invocación | Matriz de capacidades y prueba `/root/prueba_lectura` |
| REQ-03 | Documentar Vue y Java de forma independiente | FRONTEND.md y BACKEND.md |
| REQ-04 | Clasificar seguridad sin divulgar secretos | Registro H-01 a H-12 y controles positivos |
| REQ-05 | Validar sin servicios/datos ni cambios de código | Resultados E-01 a E-12, comprobación de integridad y diff |

## Método y alcance de evidencia

Se leyeron los siete archivos de entrada solicitados: [AGENTS raíz](../AGENTS.md), [guía de agentes](../spec/Agents/AGENTS.md), [orquestador](../spec/Orquestador/orquestador.md), [guía Java](../spec/Skills/skills.md), [buenas prácticas Vue](../spec/Frontend/vue-best-practices.md), [seguridad Vue](../spec/Frontend/vue-security.md) y [README](../README.md). También se inspeccionaron manifiestos, código relevante de seguridad, API, servicios, repositorios, componentes y pruebas, migraciones y scripts de arranque/prueba pertinentes. No es una revisión línea por línea de todos los archivos, ni pentest, ni auditoría del sistema operativo o de cuentas externas.

La terminología empleada es:

- **Vulnerabilidad confirmada:** una ruta insegura demostrada con evidencia suficiente y precondiciones identificadas; no se asigna esta categoría a una simple ausencia de prueba.
- **Riesgo potencial:** debilidad o configuración observada cuyo impacto depende de despliegue, volumen o condiciones sin comprobar.
- **Buena práctica implementada:** control visible en código; solo se llama probado en ejecución cuando existe test correspondiente.
- **No verificado:** no hay evidencia suficiente o la restricción impide ejecutar la comprobación.

## Inventario del repositorio

Se inventariaron 168 archivos seguidos por Git. Al comenzar, el único estado pendiente era `?? AGENTS.md` y `?? spec/`, que reúne cinco archivos. Se conservaron íntegros. La falta de seguimiento significa que una clonación del commit base no recibe estas instrucciones.

| Ruta | Estado real y función |
| --- | --- |
| `frontend/` | Código Vue, manifiesto, lockfile y herramientas Vite/TypeScript; node_modules instalado e ignorado |
| `backend/` | POM, 51 fuentes Java de producción, 8 de pruebas, configuración, siete migraciones y catálogo postal |
| `docs/` | Documentación funcional/técnica preexistente, diagramas HTML/SVG y los tres entregables nuevos |
| `tests/` | Tres archivos Node, más pruebas Python de base; no equivalen a una suite E2E de navegador |
| `scripts/` | Arranque/detención, gestión DB, grants, backups, importación postal, generación de diagramas y pruebas |
| `infra/db/` | Directorio existente sin archivos encontrados; no demuestra una infraestructura desplegable |
| `infrastructure/podman/` | Compose de MariaDB; infraestructura efectiva declarada |
| `spec/Agents/` | Una guía, no un catálogo de procesos especializados |
| `spec/Orquestador/` | Contrato de trabajo basado en SPEC |
| `spec/Skills/` y `spec/Frontend/` | Guías técnicas Markdown; sin SKILL.md local registrado |
| `.agents/`, `.codex/` | Directorios presentes, vacíos según inventario, de solo lectura en este entorno |
| `.local/` | Maven local y artefactos de desarrollo ignorados; no se exploraron bases, correo o datos privados |
| `.github/`, `prototype/` | No encontrados; `.gitignore` aún menciona prototype/dist |

### Inconsistencias y deuda documental

1. `infra/` e `infrastructure/` coexisten, pero solo el segundo contiene Compose. No se movió ni eliminó ninguno.
2. Las instrucciones y guías no están versionadas; son utilizables en este workspace y no reproducibles desde el commit sin incorporarlas posteriormente con autorización.
3. No hay registro local de skills especializadas ni perfiles de agentes persistentes. Las responsabilidades del orquestador son roles conceptuales.
4. La separación de capas es desigual: clientes tiene DTO/repositorio; identidad e inventario mantienen SQL en controllers y Store devuelve mapas.
5. `db-init.py` aplica V1 sin registrar automáticamente su baseline Flyway; `baseline-on-migrate=false` deja incompleto el procedimiento de instalación limpia ya advertido en README.
6. El README registra pruebas históricas; no se trasladaron esos resultados como evidencia actual. Los nuevos resultados se detallan abajo.
7. No hay scripts npm test/lint, Maven Wrapper ni configuración CI versionada encontrada. No se inventaron comandos ni instalaciones para suplirlos.

## Descubrimiento, instrucciones y skills

```mermaid
flowchart TD
    U[Solicitud y permisos del usuario] --> H[Agente principal del entorno]
    E[AGENTS.md raíz] --> G[spec/Agents/AGENTS.md]
    G --> O[spec/Orquestador/orquestador.md]
    G --> J[spec/Skills/skills.md]
    G --> V[spec/Frontend: buenas prácticas y seguridad]
    H -. consulta instrucciones .-> E
    H --> T[Herramientas reales de la sesión]
    T --> S[Subagente temporal de lectura]
    S --> R[Resultado y ACK]
    R --> H
```

La [documentación oficial de AGENTS.md](https://learn.chatgpt.com/docs/agent-configuration/agents-md) describe descubrimiento desde raíz a directorio de trabajo, precedencia de instrucciones y posibles overrides. En esta conversación la entrada raíz se recibió como instrucciones del repositorio y además se leyó desde disco. Esto acredita su disponibilidad aquí, sin atribuir una prueba a un nuevo proceso de CLI que no se pudo invocar.

`spec/Agents/AGENTS.md` está fuera de la cadena de directorios raíz→frontend/backend: se llega a él por referencia expresa del AGENTS raíz. El orquestador pide leer guías y seguir análisis→diseño→desarrollo→validación→entrega; no declara que Markdown lance procesos. Acepta que el principal haga todas las responsabilidades y condiciona delegación a autorización y herramientas.

Las rutas del AGENTS raíz y de la guía de agentes son relativas a la raíz Git. Las referencias `../Skills/` y `../Frontend/` del orquestador son relativas a `spec/Orquestador/`; las del documento Java, a `spec/Skills/`. Los destinos inspeccionados existen. Las referencias Markdown son instrucciones de carga manual, no imports ejecutables.

La [documentación oficial de skills](https://learn.chatgpt.com/docs/build-skills) describe carpetas con SKILL.md, metadatos y descubrimiento local en `.agents/skills`, entre otras ubicaciones. No se encontró esa estructura dentro del repositorio. Los nombres `spring-boot-rest-spec`, `orquestador-tallermeco-fullstack-spec`, `tallermeco-vue-best-practices` y `tallermeco-vue-security` no aparecen como skills instaladas en el catálogo de esta sesión. Pueden leerse y aplicarse como guías, como se hizo aquí; no se ha probado una invocación automática `$nombre` de ellas.

Sí hay skills del entorno, por ejemplo OpenAI Docs, creador/instalador de skills, documentos, PDF, presentaciones, hojas de cálculo y plugins. Son capacidades proporcionadas por el host, no dependencias del repositorio. Para esta auditoría se aplicó OpenAI Docs a la consulta oficial de descubrimiento. No se registró ni instaló ninguna skill del proyecto ni se modificó configuración global.

### Matriz de capacidades

| Elemento | Declarado en Markdown | Disponible en esta sesión | Ejecutado/verificado |
| --- | --- | --- | --- |
| Entrada raíz AGENTS | Sí | Sí, contexto y disco | Lectura y seguimiento de rutas |
| Guías frontend/backend | Sí | Archivos legibles | Consulta explícita y contraste con código |
| Flujo SPEC y cierre | Sí | Aplicable por el principal | SPEC documental, evidencias y cierre de esta tarea |
| Skills locales registradas | No; el propio texto aclara que no son automáticas | No encontradas | No se simuló activación por nombre |
| Agentes especializados persistentes | Responsabilidades, no procesos obligatorios | No encontrados localmente | No se inventaron agentes frontend/backend/QA |
| Subagente temporal | Delegación condicionada | `collaboration.spawn_agent` y seguimiento | Creación, resultado y ACK reales |
| Comunicación entre agentes | Contrato de tarea delegado | send_message, followup_task, list_agents, wait_agent, interrupt_agent | Se usó spawn_agent y followup_task, con retorno de resultados |
| Shell y archivos | Dependen de permisos | exec_command, apply_patch, lectura | Inventario, pruebas y documentación |
| Web y conectores/MCP | No implementados por el repo | Herramientas expuestas por host | Solo consulta web oficial; no acceso a cuentas externas |

## Prueba real de delegación y comunicación

**Autorización:** petición expresa del usuario de una prueba inocua exclusivamente de lectura. Se usó la herramienta nativa de colaboración, sin instalar frameworks.

| Paso | Evidencia de la conversación de ejecución |
| --- | --- |
| 1. Emisión | `collaboration.spawn_agent`, task_name `prueba_lectura`; tarea: leer AGENTS, comprobar rutas e inventariar directorios locales sin editar, red, servicios ni credenciales |
| 2. Creación | Herramienta devolvió task_name `/root/prueba_lectura` |
| 3. Recepción y trabajo | Resultado final del hijo identifica cwd, lectura mediante cat, comprobación test -f de cuatro guías, inventario con rg/find y ausencia de definiciones locales |
| 4. Retorno | Mensaje FINAL_ANSWER recibido por `/root`, con comandos y límites; el principal contrastó inventario y rutas mediante su propia lectura |
| 5. Seguimiento | `collaboration.followup_task` dirigido a prueba_lectura solicitó ACK sin herramientas adicionales |
| 6. Respuesta | `AUDIT-20261103-ACK: mensaje de seguimiento recibido. Mi alcance se limita a lectura e inventario, sin editar archivos, acceder a credenciales, usar red ni iniciar servicios.` |

Se demuestra recepción, ejecución y retorno, además de una segunda comunicación. La evidencia primaria está en las llamadas/respuestas de esta sesión; este documento conserva una transcripción resumida, no un log firmado ni una ejecución reproducible por CI. No se acreditan agentes persistentes autónomos, comunicación interna del backend con agentes ni un runtime multiagente versionado por TallerMeco.

El entorno anuncia cuatro slots concurrentes, incluido el principal. Es capacidad del host; no depende de CPU local ni constituye una prueba de carga. Los agentes comparten directorio y herramientas: separar contexto mediante tareas no crea aislamiento de archivos o secretos.

## Recursos del equipo y herramientas

| Recurso | Dato preliminar | Resultado observado | Conclusión |
| --- | --- | --- | --- |
| Codex CLI | 0.159.3 | command -v sin ruta; codex --version: command not found | Versión no confirmada en este shell; no se instaló ni buscó dentro de credenciales/configuración global |
| Java | 21 | OpenJDK 21.0.12.1, comando 0 | Compatible con release 21 y compilación comprobada |
| Maven | 3.9.11 local | `.local/apache-maven-3.9.11/bin/mvn --version`, 3.9.11 | Utilizable; mvn no está en PATH |
| Node / npm | 22 / 10 | v22.23.3 / 10.9.9 | Build y pruebas frontend ejecutados |
| Spring Boot | 3.5.16 declarado | POM 3.5.16, resolución offline y compilación exitosas | Dependencias necesarias en caché; no demuestra app arrancada |
| Podman | Disponible | Binario en PATH; `podman --version` falla por filesystem de solo lectura al intentar ajustar libpod | Instalación parcial observable; versión/operatividad no comprobadas. No se alteraron permisos para resolverlo |
| CPU | 8 lógicas | `nproc`: 8 | Suficiente para builds observados; no benchmark concurrente |
| RAM | ~15 GiB | `free -h`: 15 GiB total, ~11 GiB disponible; swap 2 GiB sin uso | Margen razonable para desarrollo local de una instancia |
| Disco | ~25 GiB libre | `df -h .`: 25 GiB disponibles, partición al 89% | Build actual viable; vigilar imágenes, cachés, DB y backups |
| Servicios | Sin confirmación | `ss -ltnH`: netlink no permitido | No se pudo inventariar escucha; no se afirman MariaDB/API activas o inactivas |

Los errores de Podman y ss reflejan restricciones de este entorno. Sus comprobaciones no son necesarias para las pruebas unitarias ni la documentación y no se ampliaron permisos para sortearlas. No se usó podman ps/compose up, systemctl de arranque, curl contra servicios ni acceso DB. Tampoco se afirma que Podman Compose esté instalado por la mera existencia de YAML.

**Suficiencia:** CPU/RAM/disco resultaron suficientes para los builds y tests ejecutados. Es razonable inferir capacidad para un ciclo local de frontend, backend y una base, con vigilancia de memoria y espacio. No se comprobó ese conjunto funcionando a la vez, carga, rendimiento productivo, modelos LLM locales ni múltiples agentes compilando simultáneamente. La inferencia no garantiza esos escenarios.

## Registro de seguridad, ordenado por severidad

No se asignaron CVE, CVSS ni etiquetas de vulnerabilidad confirmada sin pruebas suficientes. La severidad siguiente corresponde al riesgo condicionado, no a incidentes demostrados. Los controles positivos se presentan por separado.

| ID / severidad | Clasificación | Evidencia concreta | Impacto / condición | Recomendación |
| --- | --- | --- | --- | --- |
| H-01 / alta condicionada | Riesgo potencial | application.properties: Secure depende de COOKIE_SECURE, valor por defecto false; base URL HTTP y bind localhost por defecto | Si se expone externamente por HTTP, sesión y credenciales pueden viajar sin protección de transporte; despliegue efectivo desconocido | Verificar HTTPS, proxy, bind y Secure en entorno aislado antes de exposición |
| H-02 / media | Riesgo potencial | SecurityConfig: residual `/api/**` admite ADMIN/MECHANIC/CLIENT; cierre no API permitAll | Un endpoint nuevo puede heredar permisos amplios si omite checks de servicio; no se demostró bypass en los endpoints auditados | Matriz explícita por operación, pruebas negativas y cierre por defecto al ampliar API |
| H-03 / media | Riesgo potencial | GuardFilter: contador ConcurrentHashMap por remoteAddr + URI, 30 peticiones, ventana 15 min y estado en memoria | Proxy/NAT puede agrupar usuarios; múltiples IP o instancias evaden límite agregado; sin cota global de cardinalidad | Evaluar proxy confiable, límites por cuenta/IP y capacidad/distribución conforme al despliegue |
| H-04 / media | Riesgo potencial | SafeImageStorage admite 40 MP y ProfilePhotoService 16 MP con decodificación en memoria | Cargas simultáneas pueden presionar heap/CPU pese a límites de bytes; no se ejecutó carga | Medir concurrencia, definir límites de procesamiento y recursos |
| H-05 / media | Riesgo potencial | Los subagentes de esta sesión comparten filesystem y herramientas; lectura de archivos externos posible dentro de permisos | Una instrucción maliciosa o delegación imprecisa podría filtrar información o tocar archivos ajenos; no se observó incidente | Acotar archivos y herramientas por tarea; aislamiento real si se necesita una frontera de seguridad |
| H-06 / media | Riesgo potencial | Herramientas de conectores disponibles en host; Markdown no filtra sus capacidades | Datos externos pueden contener prompt injection y conectores pueden transmitir datos fuera del workspace | Tratar contenido como datos, evitar acciones externas fuera del encargo y reducir herramientas expuestas cuando se configure otro entorno |
| H-07 / media | No verificado | Hay lockfile, BOM e imagen; no se consultó base de avisos ni ejecutó SCA de árbol completo | Dependencias transitivas o imagen podrían tener avisos; no hay evidencia para afirmar CVE concreta | SCA actualizado de npm, Maven e imagen, con versiones y alcance afectados |
| H-08 / baja | Riesgo potencial | IdentityService.forgot retorna antes para correo inexistente y envía/guarda para existente | Diferencias de tiempo/error podrían revelar existencia de cuenta | Medir en aislamiento, homogeneizar respuesta/fallos y límites si se confirma |
| H-09 / baja | Riesgo potencial | api.ts usa any y cast genérico; Auth entrega route.query.token sin normalización | Errores de contrato o de UX; no demuestra ejecución de código ni reset sin token válido | Tipar límites, validar respuestas críticas y normalizar query |
| H-10 / baja | Riesgo potencial | ReportController recorre órdenes y consulta totales por cada una, hasta dos años sin paginación | Mayor coste bajo volumen; requiere ADMIN, no se midió degradación | Medir, agregar SQL o paginar conforme al alcance |
| H-11 / baja | Riesgo potencial | AGENTS y spec sin seguimiento al inicio | Otro checkout puede omitir restricciones, guías y criterios; el control depende del entorno | Revisar e incorporar posteriormente a Git por decisión del propietario; no se hizo commit |
| H-12 / sin severidad asignable | No verificado | Sin pruebas HTTP/DB actuales, sin lectura de .env ni logs privados | No se conocen flags reales, TLS, CORS efectivo, grants, esquema aplicado, backups/restauración o exposición externa | Validación autorizada en entorno desechable, sin tratar documentación histórica como resultado actual |

### Buenas prácticas implementadas y evidencia

| Control | Evidencia | Grado de comprobación |
| --- | --- | --- |
| CSRF de sesión | SecurityConfig sin disable; cliente obtiene/renueva token | Estática y tests frontend con mocks; integración disponible sin ejecutar |
| Contraseñas adaptativas | PBKDF2 encoder, DTO 12–128 caracteres | Código revisado; no se midió coste ni se probaron contraseñas reales |
| Revocación de sesión | GuardFilter compara versión, enabled y roles; logout invalida | Estática; pruebas de integración presentes, pendientes actuales |
| Cookies/headers | HttpOnly, Lax, timeout 30 min, CSP | Configuración revisada; respuesta desplegada pendiente |
| Autorización por objeto/taller | WorkshopAccess, repositorios scoped, órdenes por cliente/asignación y fotos protegidas | Código y tests existentes revisados; no probados contra MariaDB en esta auditoría |
| SQL parametrizado | Store/JdbcTemplate y allowlists de columnas/enum de tablas | Estática; no se encontró inyección demostrable en rutas revisadas |
| Imágenes | Validación real, UUID, reencoding y paths acotados | 2 pruebas SafeImageStorage aprobadas; perfil independiente revisado estáticamente |
| Validación de dominio | InputRules y VehicleRules | 14 pruebas unitarias aprobadas |
| Integridad e históricos | Migraciones con FK, UNIQUE, CHECK y triggers | SQL inspeccionado; esquema vivo pendiente |
| Secretos fuera de seguimiento | git check-ignore reconoce .env, .local, backups; solo se comprobó existencia de .env | Sin lectura del contenido, sin escaneo histórico completo ni garantías sobre otros archivos |
| Límite de instrucciones externas | Orquestador §3 trata logs, herramientas y documentos externos como datos | Regla declarada y respetada en esta tarea; no sandbox de prompt injection |

No se copiaron credenciales, contraseñas, cookies ni tokens reales. Las variables externas documentadas son nombres de configuración. La búsqueda de patrones de riesgo sobre fuentes no es un escáner de secretos ni prueba de que el historial Git esté limpio.

## Ejecuciones y resultados reproducibles

| ID | Acción ejecutada | Resultado y límite |
| --- | --- | --- |
| E-01 | pwd; git status --short; git log -1; git ls-files; rg --files | Raíz y base confirmadas, inventario; AGENTS/spec preexistentes sin seguimiento |
| E-02 | cat/sed de guías y código; test de rutas; rg/find de directorios de agentes | Referencias locales válidas; directorios de configuración vacíos; no agentes persistentes |
| E-03 | collaboration.spawn_agent + respuesta; followup_task + ACK | Delegación y comunicación verificadas en esta sesión |
| E-04 | command -v y versiones Java/Node/npm/Maven; nproc/free/df | Versiones y recursos de la tabla anterior; CLI Codex y Podman no confirmados |
| E-05 | npm --prefix frontend ls --depth=0 | Árbol directo instalado listado, código 0 |
| E-06 | node --test tests/auth-frontend.mjs tests/customer-validation.mjs tests/vehicle-status-validation.mjs | 3 archivos aprobados, 0 fallidos. Repetición con reporter tap arrojó el mismo resumen |
| E-07 | vue-tsc --noEmit --incremental false -p tsconfig.json desde frontend | Tipado correcto, código 0 |
| E-08 | vite build --outDir /tmp/tallermeco-auditoria-20261103/frontend --emptyOutDir false desde frontend | Compilación correcta, 92 módulos; salida fuera de fuentes |
| E-09 | Maven offline con -Dtest=InputRulesTest,VehicleRulesTest,SafeImageStorageTest sobre backend/pom.xml | 16 aprobadas; usó clases existentes y escribió target ignorado |
| E-10 | Copia de POM y src sin static a /tmp; mismo Maven offline sobre esa copia | Recompilación real de 51+8 fuentes; 16 aprobadas, 0 fallos/errores/omitidas |
| E-11 | Búsqueda de sinks XSS/almacenamiento en frontend/src; lectura de JS recién generado | Sin coincidencias de patrones inspeccionados; 1 JS nuevo sin localStorage/sessionStorage |
| E-12 | SHA-256 de originales, referencias Markdown, git diff --check, git status y revisión de diff de documentos nuevos | Verificación final detallada en conservación; no se añaden pruebas de servicios inexistentes |

Comando Maven exacto del segundo pase, desde raíz:

```sh
.local/apache-maven-3.9.11/bin/mvn -o -B -f /tmp/tallermeco-auditoria-20261103/backend/pom.xml -Dtest=InputRulesTest,VehicleRulesTest,SafeImageStorageTest test
```

Los comandos completos de frontend están en FRONTEND.md. Auth usa mocks y un bundle preexistente; el bundle nuevo se revisó separadamente. Los informes temporales son auxiliares y no un entregable versionado. No se instalaron paquetes, descargaron dependencias, iniciaron servicios ni ejecutaron migraciones. No se afirma cobertura porcentual ni seguridad integral por aprobar estos tests.

## Contraste entre contrato y comportamiento

| Instrucción del orquestador | Observación de esta auditoría |
| --- | --- |
| Leer guías según alcance | Archivos abiertos explícitamente y referencias contrastadas |
| SPEC antes de editar | Ficha, requisitos y aceptación documental establecidos antes de crear entregables |
| Respetar modo de análisis/documentación | Código funcional sin cambios; desarrollo de código no aplicable |
| No presumir herramientas ni agentes | Disponibilidad distinguida del registro y de la prueba real |
| Delegar con límites y autorización | Prueba autorizada, solo lectura; resultado revisado por principal |
| No inventar resultados | Fallos de entorno y suites de integración pendientes expresos |
| Conservar trabajo existente | Integridad original y estado Git final comprobados |
| Validar y entregar con evidencia | Compilación, unitarias, referencias y matriz de requisitos |

Este contraste acredita el comportamiento de esta ejecución dirigida por las instrucciones del host y del usuario. No demuestra que `orquestador.md` imponga gates por software, restrinja permisos o garantice el mismo comportamiento a cualquier modelo/herramienta.

## Matriz de cumplimiento de los requisitos del profesor

| Requisito | Estado | Evidencia y pendiente |
| --- | --- | --- |
| 1. Analizar orquestador y recursos | Cumplido para auditoría | Contrato, rutas, inventario y builds; capacidad concurrente/productiva no medida |
| 2. Revisar estructura, agentes y skills | Cumplido | Inventario raíz, infra/infrastructure, .agents/.codex y distinción de registro |
| 3. Documentar frontend/backend y prácticas | Cumplido | FRONTEND.md y BACKEND.md, coherentes con fuentes y límites de pruebas |
| 4. Verificar descubrimiento y uso | Parcial como capacidad autónoma | Entrada recibida/leída y guías utilizadas; no skills locales registradas, ni nuevo CLI probado |
| 5. Comunicación real con especializados | Parcial | Comunicación real con subagente temporal demostrada; especializaciones persistentes frontend/backend/seguridad/QA ausentes |
| 6. Auditar seguridad | Cumplido para revisión estática y unitarias; parcial en validación dinámica | Controles y riesgos clasificados; pendientes HTTP, DB, TLS y SCA |

La auditoría solicitada queda entregada. Las capacidades pendientes del producto o la infraestructura no se implementaron por restricción expresa; no son trabajo funcional autorizado por esta tarea.

## Conservación y validación de documentos

Los tres destinos no existían antes de escribirlos. Se generó un manifiesto SHA-256 de 174 archivos (168 versionados y seis originales sin seguimiento) en `/tmp/tallermeco-auditoria-20261103/originales.json`. La comparación final exige cero archivos originales modificados o eliminados. El manifiesto excluye artefactos ignorados como target; Maven sí regeneró reportes/recursos bajo ese directorio y las compilaciones limpias se aislaron en `/tmp`.

Se verifican enlaces locales de los tres documentos resolviendo sus rutas relativas, incluidos directorios de fuentes. No se altera docs/README.md para mantener el alcance de exactamente tres documentos. `git diff` ordinario no muestra archivos nuevos sin seguimiento: se revisa además cada entregable con `git diff --no-index /dev/null <archivo>` y sin staging.

Resultado final: 48 enlaces locales válidos, fences equilibrados y ningún error de whitespace en los tres documentos. Los 174 originales conservaron su SHA-256, sin archivos eliminados. `git diff --name-only` y `git diff --cached --name-only` quedaron vacíos. Los diffs de archivos nuevos se revisaron con `--no-index`; su código 1 indica diferencias respecto de /dev/null, no un fallo de compilación ni un error de formato.

Estado final contrastado: `?? AGENTS.md`, `?? spec/` conservados, más `?? docs/FRONTEND.md`, `?? docs/BACKEND.md` y `?? docs/AUDITORIA-ORQUESTADOR.md`; ningún archivo versionado modificado. No se realizaron commits ni pushes.

## Mejoras propuestas, sin implementar

1. **Primero:** validar HTTP/DB/TLS, permisos y recuperación con datos desechables; ejecutar SCA de lockfile, árbol Maven e imagen. La infraestructura activa permanece sin acreditar.
2. **Reproducibilidad:** revisar e incorporar las guías a control de versiones y resolver instalación limpia/Flyway con pruebas en una base nueva. No sobrescribir migraciones históricas.
3. **Skills:** si se requieren invocaciones por nombre, empaquetar las guías con SKILL.md y metadatos en una ubicación reconocida, conservando una única fuente de contenido. Validar descubrimiento después; no basta renombrar el Markdown ni declararlo disponible.
4. **Agentes especializados:** solo si el profesor exige perfiles persistentes, definir tareas/contratos por frontend, backend, seguridad y pruebas, con evidencias de invocación y retorno. La sesión ya demuestra que una delegación temporal funciona.
5. **Aislamiento:** limitar rutas, contexto y herramientas; un subagente no es una frontera de seguridad por sí mismo. Evitar lecturas globales y conectores innecesarios.
6. **Endurecimiento y mantenimiento:** revisar default de autorización, rate limiting, memoria de imágenes, contratos tipados y paginación de reportes conforme a medición y alcance.

## Tabla final por fases

| Fase | Estado | Resultado |
| --- | --- | --- |
| Análisis | Completado | Instrucciones, estructura, recursos y código inspeccionados |
| Diseño documental | Completado | SPEC, tres destinos y trazabilidad |
| Desarrollo de código | No aplica | El usuario pidió análisis/documentos y prohibió cambios funcionales |
| Documentación | Completado | Tres Markdown en español con fuentes, hallazgos y límites |
| Validación | Completada dentro del alcance seguro | Tipado/build, unitarias, comunicación, rutas y conservación; integración y despliegue pendientes explícitos |
| Entrega | Completada | Informe y matriz de requisitos; recomendaciones sin cambios de configuración |
