package com.example.conservazione.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger metadata and the Bearer-JWT security scheme wired to the operations.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Conservazione Documentale API",
                version = "1.0.0",
                description = "Servizio per la gestione dei metadati delle richieste di conservazione documentale.",
                contact = @Contact(name = "Team Conservazione"),
                license = @License(name = "MIT")
        )
)
@SecurityScheme(
        name = "bearer-jwt",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Inserire il token ottenuto da POST /api/v1/auth/login"
)
public class OpenApiConfig {
}
