# Guía del repositorio — TallerMeco (Vue + Spring Boot)

> Versión 1.1 · Actualizada: 2026-10-27. Este documento vive en `spec/Agents/AGENTS.md`. Para descubrimiento automático desde la raíz Git, se recomienda `TallerMeco/AGENTS.md` como entrada; no se asume que un agente encuentre este archivo por estar en `spec/Agents/`.

## Estructura del proyecto

- `frontend/src/` contiene la aplicación Vue 3 y TypeScript. `views/` guarda las vistas compartidas; `modules/` agrupa por dominio API, facades, tipos, componentes y vistas.
- `backend/src/main/java/mx/tallermeco/` contiene la API Spring Boot, organizada por dominio (`customer/`, `vehicle/`, `workshop/`, `identity/`, etc.). Las pruebas Java están en `backend/src/test/java/`.
- `backend/src/main/resources/db/migration/` guarda las migraciones Flyway. `tests/` contiene scripts Node y Python; `scripts/`, utilidades locales y de base de datos. Documentación y diagramas: `docs/`.

## Enrutamiento de instrucciones y alcance

- **Frontend (Vue 3 + TypeScript):** consultar `spec/Frontend/vue-best-practices.md` y, para cambios que manejen datos, formularios, rutas, sesiones o recursos externos, `spec/Frontend/vue-security.md`.
- **Backend (Spring Boot/REST):** consultar `spec/Skills/skills.md`; preserva su alcance específico y sus garantías sobre datos, seguridad y contratos.
- **Full-stack o cambios relevantes:** aplicar `spec/Orquestador/orquestador.md` con SPEC proporcional a la tarea. No exigir una SPEC extensa para arreglos triviales.
- Las rutas anteriores se interpretan desde la **raíz de TallerMeco**. No asumir que `skills.md` o `orquestador.md` se cargan automáticamente por tener extensión `.md`; el agente debe abrirlos cuando correspondan.
- Conservar código y convenciones existentes. Una mejora opcional (Pinia, Axios, ESLint, Vitest, reestructuración, lazy loading, etc.) **no** autoriza instalación o refactorización sin alcance acordado.

## Desarrollo, compilación y pruebas

Ejecuta desde la raíz:

- `./scripts/app-start.sh` inicia la base local, compila el frontend, aplica migraciones y levanta la aplicación.
- `npm --prefix frontend ci` instala dependencias; `npm --prefix frontend run dev` inicia Vite.
- `npm --prefix frontend run build` valida Vue y TypeScript y genera la compilación de producción.
- `node --test tests/auth-frontend.mjs tests/customer-validation.mjs` ejecuta pruebas de validación frontend.
- `./scripts/test-auth-backend.sh` ejecuta pruebas Maven con esquemas temporales de MariaDB. No inicialices una base existente.

## Estilo y convenciones

Usa sangría de dos espacios en Vue, TypeScript y JSON; sigue el formato Java existente y escribe paquetes en minúsculas. Usa PascalCase para componentes Vue y tipos Java; camelCase para valores TypeScript y métodos Java. Elige nombres descriptivos. Mantén la lógica frontend en su módulo y el backend en el paquete de dominio correspondiente. No se confirmó formateador ni linter global en la inspección inicial; conserva el estilo cercano y compila el frontend tras cambios de TypeScript o interfaz.

## Convenciones frontend específicas

- Mantener la división existente en `frontend/src/modules/{customers,vehicles,workshops,statuses}/` (`api/`, `facade/`, `types/`, `components/`, `views/`) cuando corresponda; no duplicar abstractions por rutina.
- El proyecto declara Vue `^3.5.0`, TypeScript `~5.9.3`, Vue Router `^4.5.0`, Vite `^7.3.0`, Tailwind CSS `^4.1.0`; son rangos de `package.json`, **no versiones instaladas confirmadas**.
- Usar `<script setup lang="ts">` para componentes nuevos salvo compatibilidad del módulo; tipar props, eventos y respuestas; evitar introducir nuevos `any` sin justificación.
- Reutilizar el cliente `/api` y la gestión de sesión/CSRF existentes; no crear flujos paralelos de autenticación sin necesidad. Los guards del router mejoran UX, **no sustituyen** autorización en Spring Boot.
- No renderizar HTML o plantillas no confiables ni introducir secretos en el frontend. Revisar la guía de seguridad antes de manejar URL, archivos subidos, contenido remoto o credenciales.
- Identificar y reportar deuda técnica **sin corregir por fuera del alcance**. Integrar mejoras a estas guías solo tras evidencia y revisión; no cambiar tres archivos por cada commit.

## Pruebas

Agrega pruebas junto al dominio: Java en `backend/src/test/java/mx/tallermeco/<dominio>/` y scripts frontend en `tests/` con nombres descriptivos. Cubre validación, autorización o compatibilidad de migraciones cuando cambien esos comportamientos. Ejecuta las pruebas pertinentes; no hay umbral de cobertura configurado.

## Commits y solicitudes de cambios

El historial usa prefijos al estilo Conventional Commits, como `feat:`, `chore:` y `fix:`. Escribe resúmenes breves en imperativo, por ejemplo: `fix: limitar búsqueda de vehículos por taller`. Describe el cambio funcional o de datos, indica las verificaciones y sus resultados, enlaza incidencias o documentación e incluye capturas para cambios de interfaz.

## Seguridad y configuración

Guarda secretos en `.env`; usa `.env.example` para documentar variables sin credenciales. No subas respaldos, bases locales ni compilaciones generadas. Agrega cambios de esquema como nuevas migraciones Flyway; no edites migraciones ya aplicadas.

## Criterios de cierre para cambios frontend

- Ejecutar `npm --prefix frontend run build` cuando se modifiquen Vue/TypeScript, si el entorno lo permite; ejecutar pruebas existentes pertinentes. **No inventar** un script `npm run test` o `npm run lint`: no aparecen declarados en el `package.json` inspeccionado.
- Para cambios de sesión/CSRF, comprobar también errores 401/403, comportamiento de logout y contratos backend cuando haya acceso al entorno. Para validación y permisos, diferenciar controles UX del frontend de controles de seguridad del servidor.
- Informar comandos ejecutados, evidencia y verificaciones pendientes; no afirmar que la seguridad queda garantizada por seguir esta guía.
