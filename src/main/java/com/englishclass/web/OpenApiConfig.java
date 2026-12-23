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
                        .description("Students, schedule, attendance, make-up classes, and prepaid billing. "
                                + "Business routes require the JWT from POST /api/v1/auth/login in Authorize."))
                .components(new Components().addSecuritySchemes("bearer", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Access token returned by login.")))
                .tags(List.of(
                        new Tag().name("Authentication").description("Signup, email confirmation, session, and password."),
                        new Tag().name("Users").description("Accounts, roles, and invitations."),
                        new Tag().name("Students").description("Student records."),
                        new Tag().name("Groups").description("Groups, enrollments, and rates."),
                        new Tag().name("Schedule").description("Schedules, blocks, generation, and sessions."),
                        new Tag().name("Attendance").description("Cancellations, attendance, and make-up classes."),
                        new Tag().name("Billing").description("Statements, payments, and balance."),
                        new Tag().name("Reports").description("Monthly and annual summaries."),
                        new Tag().name("Portal").description("What the student can see about themselves."),
                        new Tag().name("Development").description("Local profile only, for an administrator.")));
    }
}
