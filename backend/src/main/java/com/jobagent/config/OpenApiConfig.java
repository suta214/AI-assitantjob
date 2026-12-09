package com.jobagent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI jobAgentOpenApi() {
        return new OpenAPI().info(new Info()
                .title("JobAgent AI API")
                .version("1.0")
                .description("API REST de JobAgent AI. Authentification par cookie de session JA_SESSION et jeton CSRF (X-XSRF-TOKEN)."));
    }
}
