package net.bouroumana.ordermanagement.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    /** Label linking the scheme below to the requirement that uses it. */
    private static final String BEARER = "bearer";

    @Bean
    OpenAPI api() {
        return new OpenAPI()
                .info(new Info()
                        .title("Order Management system APIs")
                        .version("v1")
                        .description("API documentation"))
                // How the API is authenticated: an access token in the "Authorization: Bearer" header.
                // Swagger UI shows an "Authorize" button to paste it in.
                .components(new Components()
                        .addSecuritySchemes(BEARER, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                // Every endpoint uses it by default; "Try it out" then sends the token
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
