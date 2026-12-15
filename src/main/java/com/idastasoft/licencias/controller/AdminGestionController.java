package com.idastasoft.licencias.controller;

import com.idastasoft.licencias.model.CapaModulo;
import com.idastasoft.licencias.model.ClasificacionModulo;
import com.idastasoft.licencias.model.Desarrollador;
import com.idastasoft.licencias.model.Licencia;
import com.idastasoft.licencias.model.ModuloCatalogo;
import com.idastasoft.licencias.model.ModuloFoto;
import com.idastasoft.licencias.model.Paquete;
import com.idastasoft.licencias.model.TemaCatalogo;
import com.idastasoft.licencias.model.VersionSistema;
import com.idastasoft.licencias.model.HubAuditoria;
import com.idastasoft.licencias.repository.HubAuditoriaRepo;
import com.idastasoft.licencias.repository.DesarrolladorRepo;
import com.idastasoft.licencias.repository.LicenciaRepo;
import com.idastasoft.licencias.repository.MaquinaRepo;
import com.idastasoft.licencias.repository.ModuloCatalogoRepo;
import com.idastasoft.licencias.repository.ModuloFotoRepo;
import com.idastasoft.licencias.repository.PaqueteRepo;
import com.idastasoft.licencias.repository.TemaCatalogoRepo;
import com.idastasoft.licencias.repository.VersionSistemaRepo;
import com.idastasoft.licencias.service.HubAuditoriaService;
import com.idastasoft.licencias.service.HubConfigService;
import com.idastasoft.licencias.service.LicenciaService;
import com.idastasoft.licencias.service.PlanComprapeService;
import com.idastasoft.licencias.util.VersionSistemaUtil;
import com.idastasoft.licencias.model.HubContacto;
import com.idastasoft.licencias.service.ContactoService;
import com.idastasoft.licencias.service.ManualCatalogoService;
import com.idastasoft.licencias.service.ModuloPlanService;
import com.idastasoft.licencias.service.ParametroService;
import com.idastasoft.licencias.service.TemaCatalogoService;
import com.idastasoft.licencias.service.ValoracionService;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/gestion")
public class AdminGestionController {

    private final LicenciaRepo licenciaRepo;
    private final PaqueteRepo paqueteRepo;
    private final MaquinaRepo maquinaRepo;
    private final LicenciaService licenciaService;
    private final ModuloCatalogoRepo moduloRepo;
    private final ModuloFotoRepo fotoRepo;
    private final VersionSistemaRepo versionRepo;
    private final DesarrolladorRepo desarrolladorRepo;
    private final HubConfigService hubConfigService;
    private final ValoracionService valoracionService;
    private final TemaCatalogoService temaCatalogoService;
    private final TemaCatalogoRepo temaCatalogoRepo;
    private final PlanComprapeService planComprapeService;
    private final ModuloPlanService planService;
    private final ContactoService contactoService;
    private final ParametroService parametroService;
    private final ManualCatalogoService manualService;
    private final HubAuditoriaService auditoria;

    public AdminGestionController(LicenciaRepo licenciaRepo,
                                  PaqueteRepo paqueteRepo, MaquinaRepo maquinaRepo,
                                  LicenciaService licenciaService,
                                  ModuloCatalogoRepo moduloRepo,
                                  ModuloFotoRepo fotoRepo,
                                  VersionSistemaRepo versionRepo,
                                  DesarrolladorRepo desarrolladorRepo,
                                  HubConfigService hubConfigService,
                                  ValoracionService valoracionService,
                                  TemaCatalogoService temaCatalogoService,
                                  TemaCatalogoRepo temaCatalogoRepo,
                                   PlanComprapeService planComprapeService,
                                   ModuloPlanService planService,
                                   ContactoService contactoService,
                                   ParametroService parametroService,
                                   ManualCatalogoService manualService,
                                   HubAuditoriaService auditoria) {
        this.licenciaRepo = licenciaRepo;
        this.paqueteRepo = paqueteRepo;
        this.maquinaRepo = maquinaRepo;
        this.licenciaService = licenciaService;
        this.moduloRepo = moduloRepo;
        this.fotoRepo = fotoRepo;
        this.versionRepo = versionRepo;
        this.desarrolladorRepo = desarrolladorRepo;
        this.hubConfigService = hubConfigService;
        this.valoracionService = valoracionService;
        this.temaCatalogoService = temaCatalogoService;
        this.temaCatalogoRepo = temaCatalogoRepo;
        this.planComprapeService = planComprapeService;
        this.planService = planService;
        this.contactoService = contactoService;
        this.parametroService = parametroService;
        this.manualService = manualService;
        this.auditoria = auditoria;
    }

    /** MEJ-02: una sola via de registro; nunca guarda claves ni passwords. */
    private void auditar(String accion, String entidad, String id, String detalle) {
        String usuario = org.springframework.security.core.context.SecurityContextHolder.getContext()
                .getAuthentication() == null ? "sistema"
                : org.springframework.security.core.context.SecurityContextHolder.getContext()
                        .getAuthentication().getName();
        auditoria.registrar(usuario, accion, entidad, id, detalle);
    }

    // ─── LICENCIAS ──────────────────────────────
    @GetMapping("/licencias")
    public ResponseEntity<?> listarLicencias() {
        return ResponseEntity.ok(licenciaRepo.findAll());
    }

    /**
     * Plan del marketplace Comprape de una licencia (docs/comprape.md R8/R9).
     * El admin contractor/cambia el plan; PLUS es mensual y SIN permanente, por eso
     * la vigencia es obligatoria y futura cuando se contrata PLUS.
     */
    @GetMapping("/licencias/{id}/comprape")
    public ResponseEntity<?> verPlanComprape(@PathVariable Long id) {
        return ResponseEntity.ok(planComprapeService.verPlan(id));
    }

    @PutMapping("/licencias/{id}/comprape")
    @Transactional
    public ResponseEntity<?> guardarPlanComprape(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        String plan = (String) body.get("plan");
        String vigencia = (String) body.get("vigenciaHasta");
        try {
            return ResponseEntity.ok(planComprapeService.guardarPlan(id, plan, vigencia));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.ok(Map.of("ok", false, "mensaje", e.getMessage()));
        }
    }

    @PostMapping("/licencias")
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public ResponseEntity<?> crearLicencia(@RequestBody Map<String, Object> body) {
        try {
            return crearLicenciaInterno(body);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        }
    }

    private ResponseEntity<?> crearLicenciaInterno(Map<String, Object> body) {
        Licencia l = new Licencia();
        l.setNombre((String) body.getOrDefault("nombre", ""));
        l.setApellido((String) body.getOrDefault("apellido", ""));
        l.setCorreo((String) body.getOrDefault("correo", ""));
        String clave = (String) body.get("claveActivacion");
        l.setClaveActivacion(clave != null && !clave.isBlank() ? clave
            : UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        l.setMaquinasPermitidas(Integer.parseInt(String.valueOf(body.getOrDefault("maquinasPermitidas", 1))));
        l.setVigenciaUnidad(Licencia.UnidadVigencia.valueOf(
            ((String) body.getOrDefault("vigenciaUnidad", "MESES")).toUpperCase()));
        l.setVigenciaValor(Integer.parseInt(String.valueOf(body.getOrDefault("vigenciaValor", 12))));
        l.setFechaInicio(LocalDateTime.now());
        l.setActiva(true);
        Licencia guardada = licenciaRepo.save(l);
        // Terminos por modulo: detalle explicito o herencia de la global.
        Object det = body.get("modulosDetalle");
        if (det instanceof List) {
            licenciaService.guardarTerminos(guardada, (List<Map<String, Object>>) det);
        } else {
            licenciaService.heredarTerminos(guardada, (List<String>) body.getOrDefault("modulos", List.of()));
        }
        licenciaService.recalcularDispositivos(guardada);
        auditar("CREAR", "Licencia", String.valueOf(guardada.getId()),
                "correo=" + guardada.getCorreo() + " modulos=" + body.getOrDefault("modulos", List.of()));
        return ResponseEntity.ok(licenciaRepo.findById(guardada.getId()).orElse(guardada));
    }

    @PutMapping("/licencias/{id}")
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public ResponseEntity<?> actualizarLicencia(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            return actualizarLicenciaInterno(id, body);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        }
    }

    private ResponseEntity<?> actualizarLicenciaInterno(Long id, Map<String, Object> body) {
        Licencia l = licenciaRepo.findById(id).orElseThrow(() -> new RuntimeException("No encontrada"));
        if (body.containsKey("nombre")) l.setNombre((String) body.get("nombre"));
        if (body.containsKey("apellido")) l.setApellido((String) body.get("apellido"));
        if (body.containsKey("correo")) l.setCorreo((String) body.get("correo"));
        if (body.containsKey("maquinasPermitidas")) l.setMaquinasPermitidas(Integer.parseInt(String.valueOf(body.get("maquinasPermitidas"))));
        if (body.containsKey("vigenciaUnidad")) l.setVigenciaUnidad(Licencia.UnidadVigencia.valueOf(((String) body.get("vigenciaUnidad")).toUpperCase()));
        if (body.containsKey("vigenciaValor")) l.setVigenciaValor(Integer.parseInt(String.valueOf(body.get("vigenciaValor"))));
        if (body.containsKey("activa")) l.setActiva(Boolean.parseBoolean(String.valueOf(body.get("activa"))));
        licenciaRepo.save(l);
        // Con detalle explicito manda el detalle; con lista simple se hereda
        // la (nueva) vigencia global. Sin ninguno no se tocan los terminos.
        Object det = body.get("modulosDetalle");
        if (det instanceof List) {
            licenciaService.guardarTerminos(l, (List<Map<String, Object>>) det);
        } else if (body.containsKey("modulos")) {
            licenciaService.heredarTerminos(l, (List<String>) body.get("modulos"));
        }
        licenciaService.recalcularDispositivos(l);
        auditar("ACTUALIZAR", "Licencia", String.valueOf(id), "campos=" + body.keySet());
        return ResponseEntity.ok(licenciaRepo.findById(id).orElse(l));
    }

    @DeleteMapping("/licencias/{id}")
    public ResponseEntity<?> eliminarLicencia(@PathVariable Long id) {
        auditar("ELIMINAR", "Licencia", String.valueOf(id), null);
        licenciaRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // ─── MAQUINAS (dispositivos de una licencia) ─────────
    @GetMapping("/licencias/{id}/maquinas")
    public ResponseEntity<?> maquinas(@PathVariable Long id) {
        return ResponseEntity.ok(licenciaService.maquinasDeLicencia(id));
    }

    @PostMapping("/licencias/{id}/maquinas/{idHardware}/desactivar")
    public ResponseEntity<?> desactivar(@PathVariable Long id, @PathVariable String idHardware) {
        boolean ok = licenciaService.desactivarMaquina(id, idHardware);
        return ResponseEntity.ok(Map.of("ok", ok, "mensaje",
            ok ? "Maquina desactivada. El equipo cerrara sesion en KUSKA." : "Maquina no encontrada"));
    }

    @DeleteMapping("/licencias/{id}/maquinas/{idHardware}")
    public ResponseEntity<?> eliminarMaquina(@PathVariable Long id, @PathVariable String idHardware) {
        boolean ok = licenciaService.eliminarMaquina(id, idHardware);
        if (!ok) {
            return ResponseEntity.badRequest().body(Map.of("ok", false,
                "mensaje", "No se pudo eliminar: primero desvincula la maquina o no existe."));
        }
        return ResponseEntity.ok(Map.of("ok", true, "mensaje", "Registro eliminado."));
    }

    // ─── PAQUETES ──────────────────────────────
    @GetMapping("/paquetes")
    public ResponseEntity<?> listarPaquetes() {
        return ResponseEntity.ok(paqueteRepo.findAll());
    }

    @PostMapping("/paquetes")
    public ResponseEntity<?> crearPaquete(@RequestBody Map<String, Object> body) {
        Paquete p = new Paquete();
        p.setNombre((String) body.getOrDefault("nombre", ""));
        p.setDescripcion((String) body.getOrDefault("descripcion", ""));
        p.setModulos((List<String>) body.getOrDefault("modulos", List.of()));
        p.setPrecio(BigDecimal.valueOf(Double.parseDouble(String.valueOf(body.getOrDefault("precio", 0)))));
        p.setActivo(true);
        return ResponseEntity.ok(paqueteRepo.save(p));
    }

    @PutMapping("/paquetes/{id}")
    public ResponseEntity<?> actualizarPaquete(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Paquete p = paqueteRepo.findById(id).orElseThrow(() -> new RuntimeException("No encontrado"));
        if (body.containsKey("nombre")) p.setNombre((String) body.get("nombre"));
        if (body.containsKey("descripcion")) p.setDescripcion((String) body.get("descripcion"));
        if (body.containsKey("modulos")) p.setModulos((List<String>) body.get("modulos"));
        if (body.containsKey("precio")) p.setPrecio(BigDecimal.valueOf(Double.parseDouble(String.valueOf(body.get("precio")))));
        if (body.containsKey("activo")) p.setActivo(Boolean.parseBoolean(String.valueOf(body.get("activo"))));
        return ResponseEntity.ok(paqueteRepo.save(p));
    }

    @DeleteMapping("/paquetes/{id}")
    public ResponseEntity<?> eliminarPaquete(@PathVariable Long id) {
        paqueteRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // ─── CATALOGO DE MODULOS (oficiales y terceros) ─────────
    @GetMapping("/catalogo/modulos")
    public ResponseEntity<?> listarCatalogo() {
        var todos = moduloRepo.findAll();
        for (ModuloCatalogo m : todos) {
            m.setFotoIds(fotoRepo.findByModuloIdOrderByOrdenAscIdAsc(m.getId())
                    .stream().map(ModuloFoto::getId).toList());
            m.setPlanes(planService.planesPublicos(m.getId(), m));
        }
        return ResponseEntity.ok(todos);
    }

    @PostMapping("/catalogo/modulos")
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public ResponseEntity<?> crearModuloCatalogo(@RequestBody Map<String, Object> body) {
        try {
            // REQ-HUB-QA-02-04 (F-04): una clave repetida es un rechazo de
            // validacion, no un 500 con el SQL de la restriccion de unicidad.
            String claveNueva = body.get("clave") == null ? null : String.valueOf(body.get("clave")).trim();
            if (claveNueva != null && !claveNueva.isEmpty() && moduloRepo.findByClave(claveNueva) != null) {
                return ResponseEntity.badRequest().body(java.util.Map.of("ok", false,
                        "mensaje", "Ya existe un modulo con esa clave."));
            }
            ModuloCatalogo m = new ModuloCatalogo();
            aplicarCamposModulo(m, body);
            // REQ-HUB-CAT-01: validar TODO antes de escribir. Si algun precio es
            // invalido no queda un modulo a medio crear con planes ausentes.
            Map<String, BigDecimal> precios = preciosDeAlta(body, m);
            planService.validarPlanesDeAlta(m, precios);
            ModuloCatalogo guardado = moduloRepo.save(m);
            for (Map.Entry<String, BigDecimal> e : precios.entrySet()) {
                if (e.getValue() == null) continue; // plan no ofrecido
                Map<String, Object> plan = new LinkedHashMap<>();
                plan.put("tipo", e.getKey());
                plan.put("periodos", 1);
                plan.put("precio", e.getValue());
                if ("ANUAL".equals(e.getKey())) plan.put("precioManual", Boolean.TRUE);
                planService.guardar(guardado, plan);
            }
            // H-04: el campo legacy sigue siendo diagnostico; se sincroniza con
            // el plan de entrada para que el panel no muestre "precio divergente".
            List<Map<String, Object>> planes = planService.planesPublicos(guardado.getId(), guardado);
            guardado.setPrecio(planService.precioDeEntrada(planes, guardado, guardado.getPrecio()));
            moduloRepo.save(guardado);
            // REQ-AYU-02: un modulo oficial dado de alta despues del arranque
            // recibe su guia de fabrica en el mismo acto (nunca sobreescribe).
            manualService.sembrarParaModulo(guardado);
            auditar("CREAR", "ModuloCatalogo", String.valueOf(guardado.getId()),
                    "clave=" + guardado.getClave() + " tipo=" + guardado.getTipo()
                            + " capa=" + guardado.capaTexto() + " clasificacion=" + guardado.clasificacionTexto());
            return ResponseEntity.ok(guardado);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // Carrera: otro admin creo la misma clave entre el pre-check y el
            // save. El motivo sigue siendo accionable y nunca filtra SQL.
            return ResponseEntity.badRequest().body(Map.of("ok", false,
                    "mensaje", "Ya existe un modulo con esa clave."));
        }
    }

    @PutMapping("/catalogo/modulos/{id}")
    public ResponseEntity<?> actualizarModuloCatalogo(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        ModuloCatalogo m = moduloRepo.findById(id).orElse(null);
        if (m == null) return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "Modulo no encontrado"));
        try {
            aplicarCamposModulo(m, body);
            auditar("ACTUALIZAR", "ModuloCatalogo", String.valueOf(id), "campos=" + body.keySet());
            return ResponseEntity.ok(moduloRepo.save(m));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        }
    }

    @DeleteMapping("/catalogo/modulos/{id}")
    public ResponseEntity<?> eliminarModuloCatalogo(@PathVariable Long id) {
        auditar("ELIMINAR", "ModuloCatalogo", String.valueOf(id), null);
        moduloRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // ─── MANUAL DE USO POR MODULO (REQ-AYU-02) ───────────────────
    // El panel admin edita SOLO este campo (no mezcla con el PUT del modulo):
    // es un documento con su propio contrato y validacion.
    @GetMapping("/catalogo/modulos/{id}/manual")
    public ResponseEntity<?> verManualModulo(@PathVariable Long id) {
        ModuloCatalogo m = moduloRepo.findById(id).orElse(null);
        if (m == null) return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "Modulo no encontrado"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("id", m.getId());
        out.put("clave", m.getClave());
        out.put("nombre", m.getNombre());
        out.putAll(manualService.publico(m));
        return ResponseEntity.ok(out);
    }

    @PutMapping("/catalogo/modulos/{id}/manual")
    // NO @Transactional aqui: el servicio ya es transaccional. Un catch en una
    // tx externa envenena el commit y convierte el 400 esperado en 500 (11.449).
    public ResponseEntity<?> guardarManualModulo(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            Object raw = body.get("manual");
            String json;
            if (raw == null || (raw instanceof String s && s.isBlank())) {
                json = null; // quitar el manual: el desktop cae al manifest
            } else if (raw instanceof String s) {
                json = s;
            } else {
                json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(raw);
            }
            return ResponseEntity.ok(manualService.guardar(id, json));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "No se pudo guardar el manual: " + e.getMessage()));
        }
    }

    // ─── MEDIOS DE CONTACTO del soporte (REQ-HUB-PLANES-01) ───────
    // La Tienda los muestra en el modal "Mejorar Plan". Viven en BD
    // (hub_contacto): el disco del hosting es efimero, un archivo se
    // perderia en cada redesplegue.
    @GetMapping("/config/contacto")
    public ResponseEntity<?> verContacto() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("contacto", contactoService.mapaAdmin());
        out.put("sitioWeb", hubConfigService.getSitioWeb());
        return ResponseEntity.ok(out);
    }

    @PutMapping("/config/contacto")
    public ResponseEntity<?> guardarContacto(@RequestBody Map<String, Object> body) {
        Object datos = body.get("contacto");
        HubContacto c = contactoService.guardar(datos instanceof Map ? castMapa(datos) : body);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("mensaje", "Medios de contacto guardados.");
        out.put("contacto", c.comoMapa(true));
        return ResponseEntity.ok(out);
    }

    /**
     * Parametros editables en caliente (REQ-HUB-DESCUBRIMIENTO-01): URL publica
     * del Hub, URL de la tienda Comprape y el aviso de mudanza de hosting.
     *
     * <p>Viven en BD y no en hub-config.json a proposito: un aviso de mudanza
     * tiene que poder publicarse SIN redesplegar (para cuando se necesita, el
     * Hub viejo ya cayo) y el disco del hosting es efimero.</p>
     */
    @GetMapping("/config/parametros")
    public ResponseEntity<?> verParametros() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("parametros", parametroService.mapa());
        return ResponseEntity.ok(out);
    }

    @PutMapping("/config/parametros")
    public ResponseEntity<?> guardarParametros(@RequestBody Map<String, Object> body) {
        Object datos = body.get("parametros");
        Map<String, Object> mapa = datos instanceof Map ? castMapa(datos) : body;
        try {
            parametroService.guardarVarios(mapa, "admin");
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("mensaje", "Parametros guardados.");
        out.put("parametros", parametroService.mapa());
        return ResponseEntity.ok(out);
    }

    /**
     * Factor del precio ANUAL (REQ-HUBPAQ-01). El admin pone el numero y el
     * sistema calcula {@code anual = mensual × factor}; el anual nunca se
     * escribe a mano en el plan.
     */
    @GetMapping("/config/anual-factor")
    public ResponseEntity<?> verFactorAnual() {
        return ResponseEntity.ok(Map.of("ok", true, "factor", parametroService.factorAnual(),
                "min", ParametroService.ANUAL_FACTOR_MIN, "max", ParametroService.ANUAL_FACTOR_MAX));
    }

    @PutMapping("/config/anual-factor")
    public ResponseEntity<?> guardarFactorAnual(@RequestBody Map<String, Object> body) {
        try {
            int factor = parametroService.guardarFactorAnual(body.get("factor"), "admin");
            return ResponseEntity.ok(Map.of("ok", true, "factor", factor,
                    "mensaje", "Factor anual guardado. Los planes ANUAL ya existentes no se reescriben."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMapa(Object o) {
        return (Map<String, Object>) o;
    }

    // ─── PLANES DEL MODULO (REQ-HUB-PLANES-01) ───────────────
    // Cada plan tiene su PROPIO precio; no todos los modulos ofrecen los tres
    // (mensual/anual/permanente). Si el modulo no tiene planes, la Tienda
    // sintetiza uno desde los campos legacy del modulo.
    @GetMapping("/catalogo/modulos/{id}/planes")
    public ResponseEntity<?> listarPlanes(@PathVariable Long id) {
        ModuloCatalogo m = moduloRepo.findById(id).orElse(null);
        if (m == null) {
            return ResponseEntity.status(404).body(Map.of("ok", false, "mensaje", "Modulo no encontrado"));
        }
        return ResponseEntity.ok(planService.listarAdmin(m));
    }

    /** Crea o actualiza el plan de ese tipo (uno por tipo y modulo). */
    @PostMapping("/catalogo/modulos/{id}/planes")
    public ResponseEntity<?> guardarPlan(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        ModuloCatalogo m = moduloRepo.findById(id).orElse(null);
        if (m == null) {
            return ResponseEntity.status(404).body(Map.of("ok", false, "mensaje", "Modulo no encontrado"));
        }
        try {
            return ResponseEntity.ok(planService.guardar(m, body));
        } catch (IllegalArgumentException e) {
            // Validacion: 400 con el motivo (el panel lo muestra tal cual).
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        }
    }

    @DeleteMapping("/catalogo/modulos/{id}/planes/{planId}")
    public ResponseEntity<?> eliminarPlan(@PathVariable Long id, @PathVariable Long planId) {
        return planService.eliminar(id, planId)
                ? ResponseEntity.ok(Map.of("ok", true))
                : ResponseEntity.status(404).body(Map.of("ok", false, "mensaje", "Plan no encontrado"));
    }

    // ─── FOTOS DEL MODULO (max 10, REQ-HUB-FOTOS-01) ─────────
    // En BD (base64): el disco del hosting es efimero y en filesystem se
    // perderian con cada redeploy. Tope 1 MB por foto, solo PNG/JPEG/WebP.
    @PostMapping("/catalogo/modulos/{id}/fotos")
    public ResponseEntity<?> subirFoto(@PathVariable Long id,
                                       @RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        ModuloCatalogo m = moduloRepo.findById(id).orElse(null);
        if (m == null) return ResponseEntity.status(404).body(Map.of("ok", false, "mensaje", "Modulo no encontrado"));
        if (fotoRepo.countByModuloId(id) >= 10) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "Maximo 10 fotos por modulo"));
        }
        String mime = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        if (!mime.equals("image/png") && !mime.equals("image/jpeg") && !mime.equals("image/webp")) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "Solo PNG, JPEG o WebP"));
        }
        if (file.getSize() > 1024 * 1024) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "Maximo 1 MB por foto"));
        }
        try {
            ModuloFoto f = new ModuloFoto();
            f.setModulo(m);
            f.setNombre(file.getOriginalFilename() != null ? file.getOriginalFilename() : "foto");
            f.setMime(mime);
            f.setDatos(java.util.Base64.getEncoder().encodeToString(file.getBytes()));
            int max = fotoRepo.findByModuloIdOrderByOrdenAscIdAsc(id).stream()
                    .mapToInt(ModuloFoto::getOrden).max().orElse(-1);
            f.setOrden(max + 1);
            ModuloFoto g = fotoRepo.save(f);
            return ResponseEntity.ok(Map.of("ok", true, "id", g.getId()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "No se pudo guardar la foto"));
        }
    }

    @GetMapping("/catalogo/modulos/{id}/fotos")
    public ResponseEntity<?> listarFotos(@PathVariable Long id) {
        if (!moduloRepo.existsById(id)) {
            return ResponseEntity.status(404).body(Map.of("ok", false, "mensaje", "Modulo no encontrado"));
        }
        var out = fotoRepo.findByModuloIdOrderByOrdenAscIdAsc(id).stream().map(f -> Map.of(
                "id", f.getId(), "nombre", f.getNombre(), "mime", f.getMime(), "orden", f.getOrden()));
        return ResponseEntity.ok(out.toList());
    }

    @DeleteMapping("/catalogo/modulos/{id}/fotos/{fotoId}")
    public ResponseEntity<?> eliminarFoto(@PathVariable Long id, @PathVariable Long fotoId) {
        ModuloFoto f = fotoRepo.findById(fotoId).orElse(null);
        if (f == null || !f.getModulo().getId().equals(id)) {
            return ResponseEntity.status(404).body(Map.of("ok", false, "mensaje", "Foto no encontrada"));
        }
        fotoRepo.deleteById(fotoId);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    /** Icono del modulo (upload PNG/JPEG/WebP <= 512 KB, se guarda data-URL). */
    @PostMapping("/catalogo/modulos/{id}/icono")
    public ResponseEntity<?> subirIcono(@PathVariable Long id,
                                        @RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        ModuloCatalogo m = moduloRepo.findById(id).orElse(null);
        if (m == null) return ResponseEntity.status(404).body(Map.of("ok", false, "mensaje", "Modulo no encontrado"));
        String mime = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        if (!mime.equals("image/png") && !mime.equals("image/jpeg") && !mime.equals("image/webp")) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "Solo PNG, JPEG o WebP"));
        }
        if (file.getSize() > 512 * 1024) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "Maximo 512 KB para el icono"));
        }
        try {
            String b64 = java.util.Base64.getEncoder().encodeToString(file.getBytes());
            m.setIconoUrl("data:" + mime + ";base64," + b64);
            moduloRepo.save(m);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "No se pudo guardar el icono"));
        }
    }

    /**
     * REQ-HUB-CAT-01: los tres precios del alta. Un valor ausente/vacio significa
     * "plan no ofrecido" (null), no cero. Clientes viejos que solo envian el
     * precio legacy siguen obteniendo un TRIENAL con ese precio.
     */
    private Map<String, BigDecimal> preciosDeAlta(Map<String, Object> body, ModuloCatalogo m) {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        if (m.getTipo() == ModuloCatalogo.TipoLicencia.GRATIS) return out;
        out.put("MENSUAL", precioDeAlta(body.get("precioMensual")));
        out.put("ANUAL", precioDeAlta(body.get("precioAnual")));
        out.put("TRIENAL", precioDeAlta(body.get("precioTrienal")));
        if (out.values().stream().allMatch(java.util.Objects::isNull) && body.get("precio") != null) {
            out.put("TRIENAL", precioDeAlta(body.get("precio")));
        }
        return out;
    }

    private BigDecimal precioDeAlta(Object valor) {
        if (valor == null) return null;
        String s = String.valueOf(valor).trim();
        if (s.isEmpty()) return null;
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Precio invalido: use un numero.");
        }
    }

    private void aplicarCamposModulo(ModuloCatalogo m, Map<String, Object> body) {
        if (body.containsKey("clave")) m.setClave((String) body.get("clave"));
        if (body.containsKey("nombre")) m.setNombre((String) body.get("nombre"));
        if (body.containsKey("descripcion")) m.setDescripcion((String) body.get("descripcion"));
        if (body.containsKey("imagen")) m.setImagen((String) body.get("imagen"));
        if (body.containsKey("desarrollador")) m.setDesarrollador((String) body.get("desarrollador"));
        if (body.containsKey("version")) m.setVersion((String) body.getOrDefault("version", "1.0.0"));
        //Fecha de publicacion AUTOMATICA: si no viene (o viene vacia) se usa
        //la fecha actual. Solo se respeta la enviada si trae un valor real.
        if (body.containsKey("fechaPublicacion") && body.get("fechaPublicacion") != null
                && !((String) body.get("fechaPublicacion")).isBlank()) {
            m.setFechaPublicacion(java.time.LocalDate.parse(((String) body.get("fechaPublicacion")).trim()));
        } else if (m.getFechaPublicacion() == null) {
            m.setFechaPublicacion(java.time.LocalDate.now());
        }
        if (body.containsKey("origen")) m.setOrigen(ModuloCatalogo.OrigenModulo.valueOf(((String) body.get("origen")).toUpperCase()));
        if (body.containsKey("tipo")) m.setTipo(ModuloCatalogo.TipoLicencia.valueOf(((String) body.get("tipo")).toUpperCase()));
        // REQ-HUB-CAT-03: capa y clasificacion son del catalogo, no permisos.
        // El parseo tolerante acepta "administracion"/"ADMINISTRACION" y deja
        // null (sin clasificar) para los modulos legacy.
        if (body.containsKey("capa")) m.setCapa(CapaModulo.parse(body.get("capa")));
        if (body.containsKey("clasificacion")) m.setClasificacion(ClasificacionModulo.parse(body.get("clasificacion")));
        if (body.containsKey("precio")) m.setPrecio(BigDecimal.valueOf(Double.parseDouble(String.valueOf(body.getOrDefault("precio", 0)))));
        if (body.containsKey("linkDescarga")) m.setLinkDescarga((String) body.get("linkDescarga"));
        if (body.containsKey("linkRepositorio")) m.setLinkRepositorio((String) body.get("linkRepositorio"));
        if (body.containsKey("vigenciaDias")) m.setVigenciaDias(Integer.parseInt(String.valueOf(body.getOrDefault("vigenciaDias", 0))));
        if (body.containsKey("activo")) m.setActivo(Boolean.parseBoolean(String.valueOf(body.get("activo"))));

        // REQ-HUBPAQ-01: dispositivos incluidos y descuento de temporada.
        if (body.containsKey("dispositivosIncluidos")) {
            int d = body.get("dispositivosIncluidos") == null ? 0
                    : Integer.parseInt(String.valueOf(body.get("dispositivosIncluidos")).trim());
            if (d < 0 || d > 1000)
                throw new IllegalArgumentException("Dispositivos incluidos debe estar entre 0 y 1000.");
            if (d > 0 && m.getTipo() == ModuloCatalogo.TipoLicencia.GRATIS)
                throw new IllegalArgumentException("Un modulo GRATIS no puede regalar dispositivos.");
            m.setDispositivosIncluidos(d);
        }
        if (body.containsKey("descuentoPct")) {
            Integer pct = body.get("descuentoPct") == null ? null
                    : Integer.valueOf(String.valueOf(body.get("descuentoPct")).trim());
            if (pct != null && (pct < 0 || pct > 70))
                throw new IllegalArgumentException("El descuento debe estar entre 0 y 70 %.");
            m.setDescuentoPct(pct == null || pct == 0 ? null : pct);
        }
        if (body.containsKey("descuentoInicio")) {
            String s = body.get("descuentoInicio") == null ? null : String.valueOf(body.get("descuentoInicio")).trim();
            m.setDescuentoInicio(s == null || s.isEmpty() ? null : java.time.LocalDate.parse(s));
        }
        if (body.containsKey("descuentoFin")) {
            String s = body.get("descuentoFin") == null ? null : String.valueOf(body.get("descuentoFin")).trim();
            m.setDescuentoFin(s == null || s.isEmpty() ? null : java.time.LocalDate.parse(s));
        }
        if (m.getDescuentoInicio() != null && m.getDescuentoFin() != null
                && m.getDescuentoFin().isBefore(m.getDescuentoInicio()))
            throw new IllegalArgumentException("La fecha fin del descuento no puede ser anterior al inicio.");
    }

    // ─── VERSIONES DEL SISTEMA (instalador KUSKA) ─────────
    @GetMapping("/versiones")
    public ResponseEntity<?> listarVersiones() {
        return ResponseEntity.ok(versionRepo.findAll());
    }

    /** H-03: version semver valida, URL segura y una sola version activa. */
    private String validarVersionFeed(String version, String url) {
        if (!VersionSistemaUtil.esValida(version)) {
            throw new IllegalArgumentException("La version debe tener formato X.Y.Z (ej. 2.0.1)");
        }
        if (url != null && !url.isBlank()
                && !url.startsWith("https://") && !url.startsWith("http://")) {
            throw new IllegalArgumentException("La URL del instalador debe empezar con http:// o https://");
        }
        return version.trim();
    }

    @PostMapping("/versiones")
    public ResponseEntity<?> crearVersion(@RequestBody Map<String, Object> body) {
        try {
            String version = validarVersionFeed(String.valueOf(body.getOrDefault("version", "")),
                    (String) body.get("urlDescarga"));
            desactivarOtrasVersiones(null);
            VersionSistema v = new VersionSistema();
            v.setVersion(version);
            v.setUrlDescarga((String) body.getOrDefault("urlDescarga", ""));
            v.setNotas((String) body.getOrDefault("notas", ""));
            v.setFecha(LocalDateTime.now());
            v.setActivo(true);
            VersionSistema guardada = versionRepo.save(v);
            auditar("PUBLICAR_VERSION", "VersionSistema", String.valueOf(guardada.getId()),
                    "version=" + version);
            return ResponseEntity.ok(guardada);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        }
    }

    @PutMapping("/versiones/{id}")
    public ResponseEntity<?> actualizarVersion(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        var existente = versionRepo.findById(id);
        if (existente.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("ok", false, "mensaje", "Version no encontrada"));
        }
        VersionSistema v = existente.get();
        try {
            String version = body.containsKey("version")
                    ? validarVersionFeed(String.valueOf(body.get("version")),
                            body.containsKey("urlDescarga") ? (String) body.get("urlDescarga") : v.getUrlDescarga())
                    : v.getVersion();
            v.setVersion(version);
            if (body.containsKey("urlDescarga")) v.setUrlDescarga((String) body.get("urlDescarga"));
            if (body.containsKey("notas")) v.setNotas((String) body.get("notas"));
            if (body.containsKey("activo")) v.setActivo(Boolean.parseBoolean(String.valueOf(body.get("activo"))));
            if (v.isActivo()) desactivarOtrasVersiones(id);
            auditar("ACTUALIZAR_VERSION", "VersionSistema", String.valueOf(id), "version=" + v.getVersion());
            return ResponseEntity.ok(versionRepo.save(v));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
        }
    }

    /** Solo una activa: el desktop toma la mas reciente y dos activas son ambiguas. */
    private void desactivarOtrasVersiones(Long idActiva) {
        for (VersionSistema otra : versionRepo.findAll()) {
            if (otra.isActivo() && !otra.getId().equals(idActiva)) {
                otra.setActivo(false);
                versionRepo.save(otra);
            }
        }
    }

    @DeleteMapping("/versiones/{id}")
    public ResponseEntity<?> eliminarVersion(@PathVariable Long id) {
        versionRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // ─── DESARROLLADORES (cuentas para publicar modulos terceros) ─────────
    @GetMapping("/desarrolladores")
    public ResponseEntity<?> listarDesarrolladores() {
        return ResponseEntity.ok(desarrolladorRepo.findAll());
    }

    @PostMapping("/desarrolladores")
    public ResponseEntity<?> crearDesarrollador(@RequestBody Map<String, Object> body) {
        String correo = (String) body.getOrDefault("correo", "");
        if (desarrolladorRepo.existsByCorreo(correo)) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", "El correo ya existe"));
        }
        Desarrollador d = new Desarrollador();
        d.setCorreo(correo);
        d.setNombre((String) body.getOrDefault("nombre", ""));
        String clave = (String) body.get("clave");
        d.setClave(clave != null && !clave.isBlank() ? clave : UUID.randomUUID().toString().substring(0, 8));
        d.setActivo(true);
        return ResponseEntity.ok(desarrolladorRepo.save(d));
    }

    @PutMapping("/desarrolladores/{id}")
    public ResponseEntity<?> actualizarDesarrollador(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Desarrollador d = desarrolladorRepo.findById(id).orElseThrow(() -> new RuntimeException("No encontrado"));
        if (body.containsKey("nombre")) d.setNombre((String) body.get("nombre"));
        if (body.containsKey("correo")) d.setCorreo((String) body.get("correo"));
        if (body.containsKey("clave")) d.setClave((String) body.get("clave"));
        if (body.containsKey("activo")) d.setActivo(Boolean.parseBoolean(String.valueOf(body.get("activo"))));
        return ResponseEntity.ok(desarrolladorRepo.save(d));
    }

    @DeleteMapping("/desarrolladores/{id}")
    public ResponseEntity<?> eliminarDesarrollador(@PathVariable Long id) {
        desarrolladorRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // ─── VALORACIONES (moderacion) ─────────
    @GetMapping("/valoraciones")
    public ResponseEntity<?> listarValoraciones(@RequestParam(value = "destino", required = false) String destino) {
        return ResponseEntity.ok(valoracionService.listarAdmin(destino));
    }

    @PutMapping("/valoraciones/{id}")
    public ResponseEntity<?> actualizarValoracion(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean visible = Boolean.parseBoolean(String.valueOf(body.getOrDefault("visible", true)));
        valoracionService.ocultar(id, visible);
        return ResponseEntity.ok(Map.of("ok", true, "visible", visible));
    }

    @DeleteMapping("/valoraciones/{id}")
    public ResponseEntity<?> eliminarValoracion(@PathVariable Long id) {
        valoracionService.eliminar(id);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    // ─── THEMAS DE KUSKA (catalogo de Tienda > Temas) ─────────
    // El archivo .json viaja en el body (lo lee el panel con FileReader): el Hub
    // lo valida y NORMALIZA contra el mismo contrato del desktop, asi que un
    // tema guardado aqui siempre se puede aplicar y descargar.
    @GetMapping("/catalogo/temas")
    public ResponseEntity<?> listarTemas() {
        return ResponseEntity.ok(temaCatalogoService.listarTodos());
    }

    @PostMapping("/catalogo/temas")
    public ResponseEntity<?> crearTema(@RequestBody Map<String, Object> body,
                                       @RequestHeader(value = "X-Admin-Usuario", required = false) String usuario) {
        Map<String, Object> r = temaCatalogoService.crear(body, usuario);
        return Boolean.TRUE.equals(r.get("ok")) ? ResponseEntity.ok(r) : ResponseEntity.badRequest().body(r);
    }

    @PutMapping("/catalogo/temas/{id}")
    public ResponseEntity<?> actualizarTema(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> r = temaCatalogoService.actualizar(id, body);
        return Boolean.TRUE.equals(r.get("ok")) ? ResponseEntity.ok(r) : ResponseEntity.badRequest().body(r);
    }

    @GetMapping("/catalogo/temas/{id}/contenido")
    public ResponseEntity<?> contenidoTema(@PathVariable Long id) {
        var r = temaCatalogoRepo.findById(id);
        if (r.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("ok", false, "mensaje", "Tema no encontrado"));
        }
        TemaCatalogo t = r.get();
        return ResponseEntity.ok(Map.of("ok", true, "clave", t.getClave(), "contenido", t.getContenido()));
    }

    @DeleteMapping("/catalogo/temas/{id}")
    public ResponseEntity<?> eliminarTema(@PathVariable Long id) {
        Map<String, Object> r = temaCatalogoService.eliminar(id);
        return Boolean.TRUE.equals(r.get("ok")) ? ResponseEntity.ok(r) : ResponseEntity.status(404).body(r);
    }

    // ─── CONFIG DEL HUB (comision) ─────────
    @GetMapping("/config")
    public ResponseEntity<?> obtenerConfig() {
        return ResponseEntity.ok(Map.of("comision", hubConfigService.getComision()));
    }

    // ─── AUDITORIA DEL HUB (MEJ-02) ─────────
    @GetMapping("/auditoria")
    public ResponseEntity<?> auditoria(@RequestParam(value = "limite", defaultValue = "50") int limite) {
        return ResponseEntity.ok(auditoria.recientes(limite));
    }
}
