package com.klasifika.config;

import com.klasifika.error.RespuestaNoAutenticado;
import com.klasifika.error.RespuestaNoAutorizado;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.service.TokenSesion;
import jakarta.servlet.DispatcherType;
import java.time.Clock;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Seguridad: el login, Swagger y la entrada con código (POST /api/entrada/**) son públicos;
 * /api/competiciones/** y /api/monitores/** exigen el rol ORGANIZADOR, /api/monitor/** el rol MONITOR,
 * /api/participante/** exige el rol PARTICIPANTE
 * y todo lo demás exige estar autenticado. Los 401 y 403 salen con el formato propio {"codigos":[...]}.
 * La cabecera "Authorization: Bearer" lleva un JWT (organizadores y monitores) o un token de
 * sesión de participante; el servidor distingue uno de otro por su forma (D4).
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, RespuestaNoAutenticado noAutenticado,
                                RespuestaNoAutorizado noAutorizado, JwtDecoder jwtDecoder,
                                TokenSesion tokens, ParticipanteRepository participantes,
                                Clock reloj) throws Exception {
        // Se crea aquí y no como @Component: si fuera un bean AuthenticationProvider, Spring Boot lo
        // registraría como AuthenticationManager global y se usaría fuera de este filtro.
        SesionParticipanteProvider proveedorSesion = new SesionParticipanteProvider(tokens, participantes, reloj);
        JwtAuthenticationProvider proveedorJwt = new JwtAuthenticationProvider(jwtDecoder);
        proveedorJwt.setJwtAuthenticationConverter(convertidorDeRoles());
        // Reparte cada token entre el validador de JWT de la 001 y el de sesiones de participante
        AuthenticationManager gestor = autenticacion -> {
            String token = ((BearerTokenAuthenticationToken) autenticacion).getToken();
            return esJwt(token) ? proveedorJwt.authenticate(autenticacion)
                    : proveedorSesion.authenticate(autenticacion);
        };
        http
                // El token va en la cabecera Authorization, no en una cookie: no hay CSRF que proteger
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        // Spec 009: el cierre de una respuesta asíncrona (canal en directo) hace un segundo
                        // paso interno (ASYNC) que no debe volver a exigir el token, que puede acabar de caducar.
                        // La comprobación real es la de la petición inicial.
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/entrada/**").permitAll()
                        // Spec 011: la clasificación pública no pide credencial (el código de la ruta es el acceso)
                        .requestMatchers(HttpMethod.GET, "/api/publica/**").permitAll()
                        .requestMatchers("/api/participante/**").hasRole("PARTICIPANTE")
                        .requestMatchers("/api/competiciones/**").hasRole("ORGANIZADOR")
                        .requestMatchers("/api/monitores/**").hasRole("ORGANIZADOR")   // gestión de monitores
                        .requestMatchers("/api/monitor/**").hasRole("MONITOR")         // lo que hace el monitor
                        .anyRequest().authenticated())
                // Resource server: Spring lee "Authorization: Bearer ...", comprueba firma y caducidad
                .oauth2ResourceServer(o -> o
                        .authenticationManagerResolver(peticion -> gestor)
                        .bearerTokenResolver(resolutorDeToken())
                        // Token ausente, caducado o manipulado -> 401 propio
                        .authenticationEntryPoint(noAutenticado)
                        .accessDeniedHandler(noAutorizado))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(noAutenticado)   // sin token en una ruta protegida
                        .accessDeniedHandler(noAutorizado));       // token válido pero rol insuficiente
        return http.build();
    }

    /** Un JWT tiene exactamente dos puntos (cabecera.datos.firma); el token de sesión no tiene ninguno. */
    private static boolean esJwt(String token) {
        return token.chars().filter(c -> c == '.').count() == 2;
    }

    /**
     * Lee el token de la cabecera Authorization como siempre, salvo en /api/entrada/** y en
     * /api/publica/** (spec 011, RF32) y en POST /api/auth/login: son rutas públicas y una cabecera
     * sobrante (por ejemplo, una sesión vieja o un JWT caducado) no debe hacerlas fallar.
     */
    private BearerTokenResolver resolutorDeToken() {
        DefaultBearerTokenResolver normal = new DefaultBearerTokenResolver();
        return peticion -> {
            String ruta = peticion.getRequestURI();
            boolean publica = ruta.startsWith("/api/entrada/")
                    || ruta.startsWith("/api/publica/")
                    || (HttpMethod.POST.matches(peticion.getMethod()) && ruta.equals("/api/auth/login"));
            return publica ? null : normal.resolve(peticion);
        };
    }

    /**
     * Spring Security decide con "autoridades". Nuestro JWT trae el rol en el claim "rol"
     * ("ORGANIZADOR"); aquí lo convertimos en la autoridad "ROLE_ORGANIZADOR", que es lo que
     * busca hasRole("ORGANIZADOR"). Sin este convertidor, nadie tendría ningún rol.
     */
    private JwtAuthenticationConverter convertidorDeRoles() {
        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(jwt -> {
            String rol = jwt.getClaimAsString("rol");
            return rol == null ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + rol));
        });
        return convertidor;
    }

    /** BCrypt: hash con sal aleatoria; nunca se guarda la contraseña (RF9). */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
