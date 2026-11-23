package com.girc.config;

import com.girc.domain.entity.Usuario;
import com.girc.domain.enums.RolUsuario;
import com.girc.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

@Configuration
@Profile("dev")
public class DevAdminConfig {

    @Bean
    ApplicationRunner devAdmin(UsuarioRepository usuarios, PasswordEncoder encoder,
                               @Value("${GIRC_DEV_ADMIN_PASSWORD:}") String password) {
        return args -> {
            if (password.isEmpty()) {
                return;
            }
            if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalArgumentException("La contraseña del administrador de desarrollo debe tener "
                        + "al menos 12 caracteres y como máximo 72 bytes.");
            }
            Usuario admin = usuarios.findByEmailIgnoreCase("admin@girc.com")
                    .orElseGet(() -> Usuario.builder()
                            .email("admin@girc.com")
                            .nombreCompleto("Administrador de desarrollo")
                            .build());
            if (admin.getRol() != RolUsuario.ADMINISTRADOR
                    || admin.getPassword() == null || !encoder.matches(password, admin.getPassword())) {
                admin.setRol(RolUsuario.ADMINISTRADOR);
                admin.setPassword(encoder.encode(password));
                usuarios.save(admin);
            }
        };
    }
}
