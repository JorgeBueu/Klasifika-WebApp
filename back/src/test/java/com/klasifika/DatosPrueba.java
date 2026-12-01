package com.klasifika;

import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.OrganizacionRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.UsuarioRepository;
import com.klasifika.service.GeneradorCodigoEquipo;
import com.klasifika.service.TokenService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Datos de prueba creados con los repositorios (nunca en migraciones). Los nombres llevan un
 * sufijo aleatorio para que los tests no choquen entre sí. Los IT lo importan con @Import.
 */
@TestComponent
public class DatosPrueba {

    public static final String CONTRASENA_MONITOR = "clave-monitor-1";

    private final OrganizacionRepository organizaciones;
    private final UsuarioRepository usuarios;
    private final CompeticionRepository competiciones;
    private final PasswordEncoder encoder;
    private final TokenService tokens;
    private final CategoriaRepository categorias;
    private final EquipoRepository equipos;
    private final ParticipanteRepository participantes;
    private final PruebaRepository pruebas;
    private final JdbcTemplate jdbc;

    public DatosPrueba(OrganizacionRepository organizaciones, UsuarioRepository usuarios,
                       CompeticionRepository competiciones, PasswordEncoder encoder,
                       TokenService tokens, CategoriaRepository categorias,
                       EquipoRepository equipos, ParticipanteRepository participantes,
                       PruebaRepository pruebas, JdbcTemplate jdbc) {
        this.pruebas = pruebas;
        this.jdbc = jdbc;
        this.categorias = categorias;
        this.equipos = equipos;
        this.participantes = participantes;
        this.organizaciones = organizaciones;
        this.usuarios = usuarios;
        this.competiciones = competiciones;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    public Organizacion crearOrganizacion(String prefijo) {
        return organizaciones.save(new Organizacion(prefijo + "-" + sufijo()));
    }

    public Usuario crearUsuario(Organizacion org, Rol rol, boolean activo, String contrasena) {
        Usuario u = new Usuario(org, "u-" + sufijo(), encoder.encode(contrasena),
                "Usuario de prueba", rol);
        u.setActivo(activo);
        return usuarios.save(u);
    }


    /** Monitor de la organización con la contraseña {@link #CONTRASENA_MONITOR} (spec 005, T1). */
    public Usuario crearMonitor(Organizacion org, String nombreUsuario) {
        return usuarios.saveAndFlush(new Usuario(org, nombreUsuario, encoder.encode(CONTRASENA_MONITOR),
                "Monitor " + nombreUsuario, Rol.MONITOR));
    }

    /** Asigna (o quita, con null) el monitor de una vía por repositorio, sin pasar por la API. */
    public Prueba asignarVia(Prueba prueba, Usuario monitor) {
        prueba.setMonitor(monitor);
        return pruebas.saveAndFlush(prueba);
    }

    /**
     * Inserta un resultado directamente en la base de datos (la tabla es de la 005, T1; los
     * servicios de registro llegan en T2). El nivel se busca por su etiqueta entre los de la
     * competición de la prueba; el autor null = el propio participante.
     */
    public long crearResultado(Participante participante, Prueba prueba, String etiqueta, Usuario autor) {
        Long puntuacionId = jdbc.queryForObject("select id from puntuacion where etiqueta = ? and "
                + "competicion_id = (select competicion_id from prueba where id = ?)", Long.class,
                etiqueta, prueba.getId());
        return jdbc.queryForObject("insert into resultado (participante_id, prueba_id, puntuacion_id, "
                + "registrado_por_usuario_id, fecha_registro) values (?, ?, ?, ?, now()) returning id",
                Long.class, participante.getId(), prueba.getId(), puntuacionId,
                autor == null ? null : autor.getId());
    }

    public Competicion crearCompeticion(Organizacion org, String nombre, LocalDate fechaEvento) {
        return competiciones.save(new Competicion(org, nombre + "-" + sufijo(), fechaEvento));
    }

    /**
     * Fecha de evento válida para cualquier prueba: hoy (en Europe/Madrid, con el reloj real) más
     * un año. Así los tests no dependen de la fecha en que se ejecutan (RF7 rechaza fechas pasadas).
     */
    public static LocalDate fechaFutura() {
        return fechaFutura(Clock.systemUTC());
    }

    /** Igual, pero con el reloj del test (por ejemplo, un RelojPrueba fijado). */
    public static LocalDate fechaFutura(Clock reloj) {
        return LocalDate.ofInstant(reloj.instant(), ZoneId.of("Europe/Madrid")).plusYears(1);
    }

    /** Cambia la fecha del evento por repositorio (para preparar una fecha ya pasada). */
    public Competicion ponerFechaEvento(Competicion competicion, LocalDate fecha) {
        competicion.setFechaEvento(fecha);
        return competiciones.saveAndFlush(competicion);
    }

    /** Cambia la modalidad por repositorio (1 = individual, 2 = parejas) para preparar casos con equipos ya dados de alta. */
    public Competicion ponerModalidad(Competicion competicion, int personasPorEquipo) {
        competicion.setPersonasPorEquipo((short) personasPorEquipo);
        return competiciones.saveAndFlush(competicion);
    }

    public Categoria crearCategoria(Competicion competicion, String nombre) {
        return categorias.save(new Categoria(competicion, nombre));
    }

    /** Cambia el estado por repositorio, sin pasar por las reglas de transición (solo para preparar casos). */
    public Competicion ponerEstado(Competicion competicion, EstadoCompeticion estado) {
        competicion.setEstado(estado);
        return competiciones.saveAndFlush(competicion);
    }

    /**
     * Pone fecha_fin por repositorio (spec 010, 2.6): los tests que finalizan por la API la dejan en
     * "ahora" y caen dentro del periodo de solo lectura; con un instante de hace 30 días el plazo
     * ya venció, y con null (D57) no hay periodo.
     */
    public Competicion ponerFechaFin(Competicion competicion, Instant fechaFin) {
        Competicion actual = competiciones.findById(competicion.getId()).orElseThrow();
        actual.setFechaFin(fechaFin);
        return competiciones.saveAndFlush(actual);
    }

    /** Equipo creado por repositorio, con el código dado (sin guion). */
    public Equipo crearEquipoDirecto(Competicion competicion, Categoria categoria, String nombre,
                                     String codigo) {
        return equipos.saveAndFlush(new Equipo(competicion, categoria, nombre, codigo));
    }

    /** Participante creado por repositorio, con su PIN ya resumido con BCrypt. */
    public Participante crearParticipanteDirecto(Equipo equipo, String nombre, String pin) {
        return participantes.saveAndFlush(
                new Participante(equipo, nombre, null, encoder.encode(pin), Instant.now()));
    }

    /** Código de equipo válido y distinto en cada llamada (los códigos son únicos en toda la base). */
    public String codigoUnico() {
        return new GeneradorCodigoEquipo().nuevo();
    }

    /** Token válido para el usuario, igual que el que devolvería el login. */
    public String token(Usuario u) {
        return tokens.generar(u).token();
    }

    private static String sufijo() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
