package com.englishclass.identity;

import com.englishclass.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class BootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapRunner.class);
    private final AppProperties properties;
    private final AuthService authService;

    public BootstrapRunner(AppProperties properties, AuthService authService) {
        this.properties = properties;
        this.authService = authService;
    }

    @Override
    public void run(ApplicationArguments args) {
        AppProperties.Bootstrap bootstrap = properties.getBootstrap();
        if (!bootstrap.isEnabled()) {
            return;
        }
        if (bootstrap.getEmail() == null || bootstrap.getEmail().isBlank()
                || bootstrap.getPassword() == null || bootstrap.getPassword().isBlank()
                || bootstrap.getDisplayName() == null || bootstrap.getDisplayName().isBlank()
                || bootstrap.getTimezone() == null || bootstrap.getTimezone().isBlank()) {
            throw new IllegalStateException("El bootstrap exige correo, contraseña, nombre y zona IANA por entorno.");
        }
        authService.bootstrapTeacher(bootstrap.getEmail(), bootstrap.getPassword(), bootstrap.getDisplayName(), bootstrap.getTimezone());
        log.info("Bootstrap de la profesora revisado. La contraseña no se registra.");
    }
}
