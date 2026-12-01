package com.klasifika.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Spec 011, P6 (RF32, D30, D61): pide a los buscadores no indexar la API pública. Pone la cabecera
 * ANTES de seguir la cadena, así la llevan también las respuestas de error (404, 410, 503) que salen
 * del ManejadorErrores. Se registra para /api/publica/*.
 */
@Configuration
public class FiltroNoIndexar {

    static class Filtro extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta,
                                        FilterChain cadena) throws ServletException, IOException {
            respuesta.setHeader("X-Robots-Tag", "noindex");
            cadena.doFilter(peticion, respuesta);
        }
    }

    @Bean
    FilterRegistrationBean<Filtro> filtroNoIndexarRegistro() {
        FilterRegistrationBean<Filtro> registro = new FilterRegistrationBean<>(new Filtro());
        registro.addUrlPatterns("/api/publica/*");
        // el primero de la cadena: así la cabecera sale también si la seguridad cortara la petición
        registro.setOrder(Integer.MIN_VALUE);
        return registro;
    }
}
