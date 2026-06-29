package com.hmd.warehouseserver.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Customises the global OpenAPI document served at {@code /v3/api-docs}
 * (JSON) and rendered at {@code /swagger-ui.html}. Module-level grouping
 * is done via {@link io.swagger.v3.oas.annotations.tags.Tag} on each
 * controller; the warehouse module is the first to be annotated.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI warehouseServerOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Warehouse Server API")
                        .description("REST API for the AGV warehouse thesis project. "
                                + "Currently the warehouse module is fully documented; "
                                + "other modules are queued for OpenAPI coverage in upcoming phases.")
                        .version("0.1.0")
                        .contact(new Contact()
                                .name("Hà Minh Đức")
                                .email("haduc28704@gmail.com"))
                        .license(new License().name("Thesis — research use only")))
                .servers(List.of(
                        new Server().url("/").description("Local dev server")
                ));
    }
}
