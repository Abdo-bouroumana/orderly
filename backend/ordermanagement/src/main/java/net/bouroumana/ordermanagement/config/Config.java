package net.bouroumana.ordermanagement.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Config {

    @Bean
    OpenAPI OpenApiConfig(){
        return new OpenAPI().info(new Info()
                .title("Order Management system APIs")
                .version("v1")
                .description("API documentation"));
    }
}
