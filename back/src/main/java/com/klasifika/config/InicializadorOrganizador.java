package com.klasifika.config;

import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.OrganizacionRepository;
import com.klasifika.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Al arrancar, crea el organizador de Bonobo si todavía no hay ninguno (RF4, RF5). No va en una
 * migración porque SQL no puede leer variables de entorno ni calcular el hash BCrypt.
 */
@Component
public class InicializadorOrganizador implements ApplicationRunner {

    private final OrganizacionRepository organizaciones;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final String adminUsuario;
    private final String adminPassword;

    public InicializadorOrganizador(OrganizacionRepository organizaciones, UsuarioRepository usuarios,
                                    PasswordEncoder encoder,
                                    @Value("${klasifika.admin.usuario:}") String adminUsuario,
                                    @Value("${klasifika.admin.password:}") String adminPassword) {
        this.organizaciones = organizaciones;
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.adminUsuario = adminUsuario;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        Organizacion bonobo = organizaciones.findByNombre("Bonobo")
                .orElseThrow(() -> new IllegalStateException("No existe la organización Bonobo (migración V2)"));

        // Si ya hay un organizador no se lee ni se exige ninguna variable
        if (usuarios.existsByOrganizacionIdAndRol(bonobo.getId(), Rol.ORGANIZADOR)) {
            return;
        }
        if (adminUsuario == null || adminUsuario.isBlank()) {
            throw new IllegalStateException("Falta la variable de entorno KLASIFIKA_ADMIN_USUARIO");
        }
        if (adminPassword == null || adminPassword.isBlank()) {
            throw new IllegalStateException("Falta la variable de entorno KLASIFIKA_ADMIN_PASSWORD");
        }
        if (adminUsuario.length() > 50) {
            throw new IllegalStateException("KLASIFIKA_ADMIN_USUARIO supera 50 caracteres");
        }
        // Solo se guarda el hash; la contraseña no se escribe en ningún registro
        usuarios.save(new Usuario(bonobo, adminUsuario, encoder.encode(adminPassword),
                "Organización Bonobo", Rol.ORGANIZADOR));
    }
}
