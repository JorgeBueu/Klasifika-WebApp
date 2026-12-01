package com.klasifika.service;

import com.klasifika.dto.ContrasenaRequest;
import com.klasifika.dto.MonitorDto;
import com.klasifika.dto.MonitorRequest;
import com.klasifika.entity.Rol;
import com.klasifika.entity.Usuario;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.OrganizacionRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.ResultadoRepository;
import com.klasifika.repository.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestión de los monitores de la organización (spec 005, RF2 a RF4): alta, cambio de contraseña y
 * eliminación. No depende del estado de ninguna competición (D9).
 */
@Service
public class MonitorService {

    private static final int MAX_USUARIO = 50;
    private static final int MAX_NOMBRE = 100;
    private static final int MIN_CONTRASENA = 8;
    /** Límite de BCrypt: ignora lo que pase de 72 bytes, así que se rechaza en vez de truncar en silencio. */
    private static final int MAX_BYTES_CONTRASENA = 72;

    private final UsuarioRepository usuarios;
    private final OrganizacionRepository organizaciones;
    private final PruebaRepository pruebas;
    private final ResultadoRepository resultados;
    private final AccesoCompeticion acceso;
    private final PasswordEncoder encoder;

    public MonitorService(UsuarioRepository usuarios, OrganizacionRepository organizaciones,
                          PruebaRepository pruebas, ResultadoRepository resultados,
                          AccesoCompeticion acceso, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.organizaciones = organizaciones;
        this.pruebas = pruebas;
        this.resultados = resultados;
        this.acceso = acceso;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<MonitorDto> listar(Long organizacionId) {
        return usuarios.findByOrganizacionIdAndRolOrderByNombreCompletoAsc(organizacionId, Rol.MONITOR)
                .stream().map(MonitorService::aDto).toList();
    }

    /**
     * RF2: usuario y nombre se recortan; la contraseña no. Los códigos de los datos salen todos
     * juntos (y por campo); solo después se comprueba que el usuario no exista.
     */
    @Transactional
    public MonitorDto crear(Long organizacionId, MonitorRequest req) {
        String usuario = recortar(req == null ? null : req.nombreUsuario());
        String nombre = recortar(req == null ? null : req.nombreCompleto());
        String contrasena = req == null ? null : req.contrasena();

        List<String> codigos = new ArrayList<>();
        Map<String, String> campos = new LinkedHashMap<>();
        anotar(codigos, campos, "nombreUsuario", usuario.isEmpty() ? CodigoError.USUARIO_VACIO
                : usuario.length() > MAX_USUARIO ? CodigoError.USUARIO_DEMASIADO_LARGO : null);
        anotar(codigos, campos, "nombreCompleto", nombre.isEmpty() ? CodigoError.NOMBRE_MONITOR_VACIO
                : nombre.length() > MAX_NOMBRE ? CodigoError.NOMBRE_MONITOR_DEMASIADO_LARGO : null);
        anotar(codigos, campos, "contrasena", codigoContrasena(contrasena));
        if (!codigos.isEmpty()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, List.copyOf(codigos), campos);
        }

        // Comprobación previa para dar un error limpio en el caso normal. La garantía real es el
        // índice único: si dos altas pasan esta comprobación a la vez, una falla en el INSERT y
        // ManejadorErrores la traduce al mismo código.
        if (usuarios.existeNombreNormalizado(usuario)) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.USUARIO_DUPLICADO);
        }
        Usuario monitor = usuarios.saveAndFlush(new Usuario(organizaciones.getReferenceById(organizacionId),
                usuario, encoder.encode(contrasena), nombre, Rol.MONITOR));
        return aDto(monitor);
    }

    /** RF3: primero que el monitor exista y sea de la organización, después las reglas de la contraseña. */
    @Transactional
    public void cambiarContrasena(Long organizacionId, Long monitorId, ContrasenaRequest req) {
        Usuario monitor = usuarios.findParaModificar(monitorId, organizacionId)
                .orElseThrow(MonitorService::noEncontrado);
        String contrasena = req == null ? null : req.contrasena();
        String codigo = codigoContrasena(contrasena);
        if (codigo != null) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, codigo);
        }
        monitor.setHashContrasena(encoder.encode(contrasena));
    }

    /**
     * RF4 y RF7. Orden de bloqueos (D2): primero la fila del monitor, después las de COMPETICION
     * de todas las competiciones en las que tiene vías, por id. Así no se cruza con una asignación
     * ni con un registro suyo, que bloquean en el mismo orden.
     */
    @Transactional
    public void eliminar(Long organizacionId, Long monitorId) {
        Usuario monitor = usuarios.findParaModificar(monitorId, organizacionId)
                .orElseThrow(MonitorService::noEncontrado);
        for (Long competicionId : pruebas.competicionesConMonitor(monitorId)) {
            acceso.bloquear(competicionId);
        }
        if (resultados.existsByRegistradoPorId(monitorId)) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.MONITOR_CON_RESULTADOS);
        }
        pruebas.quitarMonitor(monitorId);
        usuarios.delete(monitor);
        usuarios.flush();
    }

    /** Código de error de una contraseña (null si vale): mínimo 8 caracteres, máximo 72 bytes en UTF-8. */
    private static String codigoContrasena(String contrasena) {
        if (contrasena == null || contrasena.length() < MIN_CONTRASENA) {
            return CodigoError.CONTRASENA_DEMASIADO_CORTA;
        }
        if (contrasena.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES_CONTRASENA) {
            return CodigoError.CONTRASENA_DEMASIADO_LARGA;
        }
        return null;
    }

    private static void anotar(List<String> codigos, Map<String, String> campos, String campo, String codigo) {
        if (codigo != null) {
            codigos.add(codigo);
            campos.put(campo, codigo);
        }
    }

    /**
     * Quita solo los espacios ASCII (U+0020) de los extremos, igual que el trim() de SQL que usan el
     * índice único y el login: así lo que se guarda y lo que compara la base de datos coinciden siempre
     * (String.strip() quitaría también tabuladores, espacios Unicode, etc.).
     */
    static String recortar(String texto) {
        if (texto == null) {
            return "";
        }
        int ini = 0;
        int fin = texto.length();
        while (ini < fin && texto.charAt(ini) == ' ') {
            ini++;
        }
        while (fin > ini && texto.charAt(fin - 1) == ' ') {
            fin--;
        }
        return texto.substring(ini, fin);
    }

    private static NegocioException noEncontrado() {
        return new NegocioException(HttpStatus.NOT_FOUND, CodigoError.MONITOR_NO_ENCONTRADO);
    }

    private static MonitorDto aDto(Usuario u) {
        return new MonitorDto(u.getId(), u.getNombreUsuario(), u.getNombreCompleto());
    }
}
