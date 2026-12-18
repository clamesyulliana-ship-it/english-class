package com.englishclass.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OpenApiConfig {

    @Bean
    OpenAPI englishClassOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("English Class API")
                        .version("0.1.0")
                        .description("Alumnos, agenda, asistencias, recuperaciones y cobros anticipados. "
                                + "Las rutas de negocio piden un JWT de POST /api/v1/auth/login en Authorize."))
                .components(new Components().addSecuritySchemes("bearer", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Access token devuelto por el inicio de sesión.")))
                .tags(List.of(
                        new Tag().name("Autenticación").description("Registro, confirmación de correo, sesión y contraseña."),
                        new Tag().name("Usuarios").description("Cuentas, roles e invitaciones."),
                        new Tag().name("Alumnos").description("Fichas de alumnos."),
                        new Tag().name("Grupos").description("Grupos, matrículas y tarifas."),
                        new Tag().name("Agenda").description("Horarios, bloqueos, generación y sesiones."),
                        new Tag().name("Asistencia").description("Cancelaciones, asistencia y recuperaciones."),
                        new Tag().name("Cobros").description("Liquidaciones, pagos y saldo."),
                        new Tag().name("Informes").description("Resúmenes mensuales y anuales."),
                        new Tag().name("Portal").description("Lo que ve el alumno sobre sí mismo."),
                        new Tag().name("Desarrollo").description("Solo el perfil local, para un administrador.")));
    }
}
