# HUB-QA-02 — Plan de pruebas riguroso del KUSKA Hub (2026-12-04)

> **Estado:** plan ejecutado para F-01…F-06 (KANBAN `HUB-QA-02`, `[?]` EN RE-PRUEBA). Pre-vuelo 2026-12-04; correcciones y verificación 2026-12-04 §9. Quedan F-07 y la comprobación de la licenciada.
> **Fecha de registro:** 2026-12-04 11:10 -05:00 (America/Lima).
> **Fuente:** pedido del usuario 2026-12-03/04 — errores reportados en `/admin`: dos `400` en
> `/api/admin/gestion/catalogo/modulos/16/planes` y bloqueo CSP `connect-src 'self'` del
> source-map de Bootstrap CDN; petición explícita de *plan riguroso*, con lentes de **UX,
> UI, ciberseguridad y ventas**, casos positivos, negativos y límite, usando **Playwright y k6**.
> **Repo:** `moodu-hub/` (subrepo propio, remote `moodu-hub`, rama `main`). Render compila con
> `Dockerfile`; `target/*.jar` **no** se commitea. Los paneles que sirve Render son los espejos
> `src/main/resources/static/<x>/index.html` (regla §11.51 de AGENTS.md).
> **Antecesor:** `docs/plan-auditoria-hub-tabs.md` (HUB-AUD-01 / HUB-12, casos §66). Este plan
> **no rehace** HUB-12: hereda sus hallazgos y se centra en el estado actual + los 4 lentes pedidos.

---

## 0. Norma aplicable (por qué un plan y no "arreglar sobre la marcha")

| Norma | Cómo se cumple aquí |
|---|---|
| **ISO/IEC/IEEE 12207** | Proceso de **verificación** (olas 0-5), **operación** (despliegue/rollback) y **mantenimiento** (correcciones), con trazabilidad por ola. |
| **ISO/IEC/IEEE 29148** | Cada pedido se convierte en requisito verificable **antes** de codificar; cada hallazgo lleva criterio de aceptación y caso de prueba. |
| **ISO/IEC/IEEE 15288** | Se prueba el **sistema completo**: Hub (JAR + BD + parámetros) + panel admin + panel cliente + API pública + core/desktop que consumen el espejo + hosting (Render/Neon). |
| **ISO/IEC/IEEE 25010** | Usabilidad y estética (9241-110), seguridad, fiabilidad/integridad, mantenibilidad, eficiencia y **adecuación funcional comercial** (lo vendido se entrega). |
| **REQ-TC-01** | Los casos `TC-HUB-QA-02-*` nacen **antes** de corregir (`casos-prueba-kamban.md` §76): positivos, negativos, límite y regresión. |
| **REQ-FECHAS-01 / REQ-ESTADO-01** | Registro ISO-8601 con zona; flujo `[ ] → [~] → [?] → [x]`, la licenciada decide; nunca se salta re-prueba. |
| **REQ-LEGAL-01** | Si un cambio toca privacidad, servicio externo, estándar nuevo o flujo de negocio, se revisan los Términos **en la misma sesión**. |
| **AGENTS.md §7** | **No se empaqueta JAR/.exe del core ni se regenera el instalador sin orden explícita.** El Hub se despliega con `push` del subrepo. |
| **browser-qa** | Perfil persistido en `moodu-hub/.browser-qa/profile.json`; evidencia en `.browser-qa/runs/`; producción **solo lectura**. |

**Regla de oro del inspector:** *no afirmar un fallo sin reproducirlo, y no ocultar un fallo porque el test pase*. Lo no ejecutado se marca `A VERIFICAR`, nunca `OK`.

---

## 1. Los cuatro lentes (roles pedidos) + el lente obligatorio del proyecto

| Lente | Pregunta central | Referencia |
|---|---|---|
| **UX** | ¿El flujo se entiende sin explicación? ¿El error dice qué hacer? ¿Hay un solo camino por acción? | 9241-110 (autodescripción, idoneidad, carga cognitiva), 25010 usabilidad |
| **UI** | ¿Columnas = cabeceras? ¿Moneda única? ¿Modal con Escape/foco/aria-label? ¿Cabe en 390 px sin desborde? | 25010 usabilidad/estética, accesibilidad |
| **Ciberseguridad** | ¿Quién puede llamar cada endpoint? ¿JWT con claim de rol? ¿Rate-limit? ¿CSP coherente con los CDNs? ¿Secretos, SSRF, XSS, IDOR, path traversal? | OWASP Top 10, 25010 seguridad |
| **Ventas** | ¿Lo que se vende se entrega? ¿PLUS/PRO/GRATIS coherentes? ¿El precio de la Tienda = el del panel? ¿Guía/foto/valoración listas para publicar? | Modelo aprobado (§11.91, §11.450, §11.517, §11.577) |
| **Contador / integridad (siempre activo)** | ¿El plan facturable tiene precio > 0, moneda y plazo? ¿Cambio de plan = movimiento auditado, no edición silenciosa? | NIC 2 / NIIF 15 como marco, 25010 integridad |

---

## 2. Alcance (inventario verificado en código y en producción)

### 2.1 Panel admin — 8 pestañas hermanas
`Licencias` · `Paquetes` · `Dispositivos` · `Catálogo` · `Valoraciones` · `Temas` · `Soporte` · `Auditoria`.
Gate: `node scripts/check-tab-nesting.mjs` + `check-vue-template.mjs` + `smoke-setup-admin.mjs`.

### 2.2 API
- **Pública:** `/api/catalogo/**` (modulos, {clave}, version-sistema, hub, contacto, portada, temas, manual de módulo), `/api/licencias/validar|estado|activar-gratuito|comprape/estado`, `/api/dispositivos/catalogo|estado`, `/api/valoraciones`, `/api/cliente/**`, `/actuator/health`.
- **Administrativa (JWT):** `/api/admin/gestion/**` — licencias, términos, planes por módulo, fotos/icono/manual, catálogo de temas, parámetros, contacto, normativas, valoraciones, auditoría.

### 2.3 Datos / periférico
`application.properties` + `application-prod.properties`, `hub-config.json`, `ParametroService` (BD), `render.yaml`, `Dockerfile`, espejos `static/admin` y `static/cliente`, y el consumidor (core + desktop: `/core/health`, Tienda, Ayuda).

### 2.4 Fuente de verdad
**Hub = verdad comercial**; core = espejo operativo; desktop = presentación. Un desajuste entre los tres es defecto, aunque cada uno esté "correcto" por separado.

---

## 3. Pre-vuelo YA EJECUTADO (2026-12-04, solo lectura en producción + JAR aislado)

| Prueba | Evidencia | Resultado |
|---|---|---|
| `/api/catalogo/modulos` en Render | 10 módulos activos; **módulo 16 `kuska_plus` con plan `PERMANENTE` 1200** | **Hallazgo F-02** (drift de datos) |
| `/admin/index.html` desplegado vs fuente/espejo | SHA-256 idéntico (`d7b4ba16…d300c`) | Código nuevo **sí** desplegado; el dato legacy no se conversó |
| JAR local en H2 aislada `:9103` (Java 21, cwd propio) | `/actuator/health` UP en 13 s; `kuska_plus` nace con `TRIENAL / 1095 días` | Runner HUB-11 funciona en BD fresca |
| Reproducción API de los 400 | `PERMANENTE` → 400; `ANUAL` → 400 "KUSKA PLUS solo admite TRIENAL"; `MENSUAL` → 400; `TRIENAL` → 200 | **F-01** confirmada |
| Reproducción en navegador (Playwright, 1440×900) | Selector "Plan a agregar" ofrece **Mensual/Anual** en `kuska_plus`; clic en Agregar → `POST /planes` 400, mensaje visible en aviso | **F-01** confirmada en UI |
| `precio: null` en plan TRIENAL | 200, se persiste **0.00** en un módulo PAGA | **F-03** confirmada |
| Alta de módulo con `clave` duplicada | **500** con SQL crudo de unicidad | **F-04** confirmada |
| `curl -D` a `/admin/index.html` | `connect-src 'self'` mientras Bootstrap se carga desde `cdn.jsdelivr.net` | **F-05** confirmada (el `.map` se bloquea con DevTools abierto; sin DevTools no se pide) |
| Consola Playwright tras login | 404 `/favicon.ico`; warning "Password field is not contained in a form" | **F-05** (ruido) |
| Playwright 390×844 | `document.scrollWidth=811` vs `clientWidth=390`, con y sin modal; `nav-tabs` `nowrap/auto` pero el documento desborda | **F-06** confirmada (H-23 incompleto) |
| k6 20 VUs × 30 s sobre 4 endpoints públicos | 10.868 requests, 0 errores, p95 **121 ms**, p99 171 ms | Baseline verde (umbral 1,5 s) |

> Entorno: JAR copiado a `/tmp/opencode/hub-qa-2026-12-03`, puerto `9103`, H2 propia, `ADMIN_USER`/`ADMIN_PASSWORD` propios de la corrida. **La BD de producción, el `:8080` del core y los procesos de VSC no se tocaron.** Scratch y navegador cerrados al terminar.

---

## 4. Hallazgos iniciales (evidencia + criterio de cierre)

| ID | Sev | Lente | Hallazgo | Evidencia | Cierre esperado |
|---|---|---|---|---|---|
| **F-01** | **P0** | Ventas / UI | El selector de planes del editor de módulo ignora la periodicidad permitida por tier: para `kuska_plus` ofrece Mensual/Anual y el backend responde 400. (`PLANOS_LIBRES` usa `TIPOS_PLAN` global, no `planesDeModulo(modEditando)`). | Playwright + API, §3 | El selector ofrece solo tipos válidos; 0 requests 400 en el flujo normal; los rechazos inválidos siguen siendo 400 por API. |
| **F-02** | **P0** | Integridad / Ventas | Drift de datos desplegados: el código nuevo está en Render (HTML idéntico) pero el catálogo público sigue publicando `PERMANENTE` para `kuska_plus`. La Tienda mostraría "Sin vencimiento" para un plan de pago. | `curl` producción vs JAR local | Tras arranque/redeploy, `/api/catalogo/modulos` muestra `TRIENAL/1095 días`; si no, el log del runner dice por qué falló. |
| **F-03** | **P1** | Contador / Ventas | `precio` ausente o `null` en un plan PAGA se persiste como `0.00` sin validación: se puede regalar un módulo por accidente. | API reproducible | 400 con motivo cuando el módulo es PAGA y el precio falta/≤0; GRATIS sigue en 0. |
| **F-04** | **P1** | Integridad / UX | Alta de módulo con `clave` repetida devuelve 500 con SQL crudo, no 400 accionable. | API reproducible | 400 "Ya existe un módulo con esa clave"; sin stack trace en la respuesta. |
| **F-05** | **P2** | Seguridad / UI | CSP `connect-src 'self'` bloquea el source-map de Bootstrap CDN; `/favicon.ico` 404; warning de password fuera de form. | `curl -D` + Playwright | 0 errores nuevos de consola en 1440 y 390; CSP sin contradicción con sus propios `style-src/font-src`. |
| **F-06** | **P1** | UI / UX | A 390 px el documento desborda (`scrollWidth 811 > 390`) aunque los tabs tengan `overflow:auto`: falta `min-width:0` en la cadena flex contenedora. | Playwright | `document.scrollWidth === clientWidth` en 390/768/1440, dentro y fuera de modal. |
| **F-07** | **P2** | Ventas / UX | Módulos de tier (`kuska_plus`, `kuska_pro`) y `comprape` aparecen "Sin guía" / "Fotos 0/10" en el scratch: la semilla de manuales cubre solo los 6 BETA. | Scratch + panel | Decisión explícita: sembrar guía para tiers o mostrar "Guía del sistema" (manual del core, §11.565) en vez de "Sin guía". |
| **F-08** | **P2** | Seguridad | Riesgos ya registrados en HUB-AUD-01 (rate-limit por IP, claim de rol, espejos, H2 console, CORS) se reverifican como **regresión**, no se reabren por defecto. | `plan-auditoria-hub-tabs.md` | Casos `SEG-*` en verde; cualquier regresión se reporta con su ID original. |

> **No se ha corregido nada todavía.** Este plan se escribe primero (REQ-TC-01); la corrección es una ola posterior autorizable.

---

## 5. Olas de ejecución

| Ola | Objetivo | Entorno | Salida |
|---|---|---|---|
| **0 — Pre-vuelo** | Inventario, espejos, secretos, propiedades, estado real de BD y deploy | Solo lectura (Render + repo) | Inventario cerrado (ya ejecutado §3) |
| **1 — Reproducción y seguridad** | F-01/F-03/F-04 en aislado; JWT/rol, rutas públicas, IDOR, CSP, rate-limit, secretos, SSRF/XSS | JAR aislado `:9103` + Playwright + `curl` | Hallazgos confirmados con evidencia; sin datos de producción |
| **2 — Integridad y ventas** | F-02; precio panel vs Tienda; planes por tier; cupo PC+móvil; factores/descuentos; versión del instalador; Comprape | Aislado + **producción solo lectura** para contrastar | Drift resuelto o explicado; contrato Hub↔core verificado |
| **3 — UX/UI** | 8 pestañas en 1440×900, 768×1024, 390×844; F-06; modales, Escape, foco, `aria-label`, moneda, columnas | Playwright sobre aislado | 0 desbordes, 0 errores nuevos de consola |
| **4 — Carga** | k6 sobre públicas y admin; umbrales; comportamiento con Render dormido (fail-open del desktop) | Aislado + host dedicado para medición final | p95 y tasa de error documentados; SLA condicionado |
| **5 — Correcciones y regresión** | Tests por hallazgo + `mvn clean test` + 3 scripts del Hub + espejos SHA | Repo local | Pase a `[?]`; la licenciada decide |
| **6 — Mejoras comerciales** | F-07 y MEJ pendientes de HUB-AUD-01 priorizadas por valor/coste | Repo local | Propuesta siguiente KANBAN (sin codificar sin autorización) |

**Regla de entorno:** todo smoke con JAR copiado a `/tmp/opencode/hub-qa-<fecha>/`, `cwd` propio, H2 propia, puerto propio. Java **21** (el JAR es class 65). Matar el PID propio, nunca por puerto (PID 0 fantasma) y nunca los javas de VSC/`:8080`.

---

## 6. Herramientas y gate de calidad

```bash
# estáticos (antes de cualquier navegador)
node scripts/check-vue-template.mjs
node scripts/smoke-setup-admin.mjs
node scripts/check-tab-nesting.mjs
sha256sum admin-web/index.html src/main/resources/static/admin/index.html   # deben coincidir

# backend
cd moodu-hub && ./mvnw clean test

# navegador (perfil moodu-hub/.browser-qa/profile.json)
# Playwright MCP: tab aislada, health probado, credenciales por referencia, sin secretos en reporte

# carga
k6 run /tmp/opencode/hub-qa-2026-12-03/k6-hub.js   # baseline ya ejecutado: p95 121 ms, 0 errores
```

**Go/No-Go para dar por probada una pestaña:**
1. Casos P/N/Límite de su familia en verde (`REQ-TC-01`).
2. Sin F P0/P1 sin corregir ni decisión explícita de diferir.
3. Sin 400 en flujo normal; errores de validación con mensaje claro y sin SQL crudo.
4. Mutaciones con gate de autorización verificable en servidor (no solo UI).
5. Espejos fuente↔`static` byte-idénticos y 3 scripts en verde.
6. `mvn clean test` en verde (errores preexistentes ajenos se documentan, no se ocultan).

---

## 7. Trazabilidad

- **12207:** verificación (0-4) → mantenimiento (5) → mejora (6).
- **29148:** `REQ-HUB-QA-02-01..08` verificables en §76; casos creados antes del código.
- **15288:** Hub + panel + API + core + desktop + BD + hosting como un solo sistema.
- **25010:** F-01/F-02 (adecuación, integridad), F-03 (integridad contable), F-04 (fiabilidad), F-05 (seguridad), F-06 (usabilidad), F-07 (adecuación comercial).
- **REQ-LEGAL-01:** reevaluar al publicar precios o siempre que se exponga dato personal nuevo (valoraciones, dispositivos). Hoy: sin cambios en Términos.

---

## 8. Estado del pre-vuelo y próximos pasos

`HUB-QA-02` se registra con 8 requisitos y **136 casos** en `casos-prueba-kamban.md` §76.
**No se empaquetó ni se pusheó nada**; el scratch, el navegador y el proceso Java de prueba fueron cerrados; la BD del usuario y su `:8080` siguen intactos.

---

## 9. Ejecución autorizada (2026-12-04) — F-01…F-06

| ID | Corrección aplicada | Verificación |
|---|---|---|
| **F-01** (P0) | `PLANOS_LIBRES(lista, op)` ya no usa `TIPOS_PLAN` global: filtra por `planesDeModulo(claveTier(op.clave))` (PLUS→TRIENAL, PRO→MENSUAL/ANUAL, resto→las tres). El template del editor pasa `modEditando`. Fuente y espejo editados juntos. | Playwright: al editar `kuska_plus` el selector solo tiene el placeholder (TRIENAL ya está); no hay opción Mensual/Anual y **0 requests 400**. `kuska_pro` conserva sus planes. |
| **F-02** (P0) | `ModuloPlanService.convertirPermanentesDePago()` tolera colisión con un TRIENAL previo: fusiona precio/estado en el TRIENAL existente y borra el PERMANENTE, en vez de dejarlo publicado. | Scratch H2 con PERMANENTE(999) + TRIENAL inactivo: arranque logueó `1 planes Permanente -> TRIENAL`; catálogo público → `TRIENAL / 999 / vigente`; consulta SQL sin fila PERMANENTE. Test de regresión nuevo. |
| **F-03** (P1) | `guardar` rechaza con 400 cuando el módulo es PAGA y el precio falta o es ≤ 0; GRATIS puede seguir en 0. | API: `TRIENAL` sin precio → 400 "El precio del plan debe ser mayor a 0"; `precio:0` → 400; `GRATIS MENSUAL 0` → 200. Test nuevo. |
| **F-04** (P1) | Alta de módulo con `clave` duplicada: pre-check por `findByClave` + catch de `DataIntegrityViolationException` para la carrera. | API: 400 "Ya existe un modulo con esa clave", sin SQL en el body. |
| **F-05** (P2) | `connect-src 'self' https://cdn.jsdelivr.net https://unpkg.com;`; `<link rel="icon" href="data:,">` en admin y cliente (fuente + espejo). | `curl -D`: CSP sin contradicción; Playwright: **0 errores de consola** (antes 404 de favicon). |
| **F-06** (P1) | La tabla "Módulos del catálogo" se envolvió en `.table-responsive`; era la que hacía crecer el documento a 811 px. | Playwright 390×844: `scrollWidth = clientWidth = 390` en Licencias, Catálogo y con el modal abierto. Captura `.browser-qa/runs/hub-qa-fix-390.png`. |

**Global:** Hub `./mvnw clean test` **130 tests, 0 fallos, 0 errores**; 3 scripts de gate sin hallazgos (172/13 identificadores expuestos, 8 pestañas hermanas, balance 0); fuente/espejo SHA-256 idénticos.

**Pendiente:** **F-07** (módulos de tier y Comprape sin guía/fotos) requiere decisión comercial: sembrar guía para tiers o mostrar la guía del core (§11.565) en vez de "Sin guía". Olas 3-5 completas (todos los tabs en 768, k6 100 VUs en host dedicado, auditoría de regresión HUB-12) y la comprobación de la licenciada. **GO condicionado:** verificar en Render tras el `push` del subrepo que el catálogo público ya no muestra `PERMANENTE` para `kuska_plus`.
