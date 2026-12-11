package com.example.approvalflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Shared infrastructure beans for password hashing and OpenAPI documentation.
 */
@Configuration
public class AppConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public OpenAPI approvalFlowOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Approval Workflow REST API")
                        .version("1.0")
                        .description("Two-collection MongoDB Approval Workflow REST API (users & requests)"));
    }
}
