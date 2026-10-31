package net.bouroumana.ordermanagement.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Config {

    OpenAPI api(){
        return new OpenAPI().info(new Info()
                .title("first OpenAPi")
                .version("v1")
                .description("API documentation"));
    }
}
