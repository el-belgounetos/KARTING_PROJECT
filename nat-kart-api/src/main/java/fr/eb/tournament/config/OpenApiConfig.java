package fr.eb.tournament.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI/Swagger configuration for API documentation.
 * Access at: http://localhost:8081/swagger-ui.html
 */
@Configuration
public class OpenApiConfig {

    private static final String ADMIN_SCHEME = "administration";

    @Bean
    public OpenAPI natKartOpenAPI() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(ADMIN_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("basic")
                        .description("Utilisateur « admin » et mot de passe d'administration")))
                .addSecurityItem(new SecurityRequirement().addList(ADMIN_SCHEME))
                .info(new Info()
                        .title("Nat-Kart Tournament API")
                        .description("API de gestion de tournois Mario Kart")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Nat-Kart Team")));
    }
}
