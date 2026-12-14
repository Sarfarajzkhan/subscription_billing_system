package com.subscript.subscription.main.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Interactive API documentation (Swagger UI) with JWT "Authorize" support.
 * Open /swagger-ui.html, call /api/auth/login, then paste the token into Authorize.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI subscriptionBillingOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Subscription Billing System API")
                        .version("1.0.0")
                        .description("Spring Boot REST API for SaaS subscriptions, plans, invoicing, "
                                + "metered usage, discounts, payments and support tickets. "
                                + "Register or log in via /api/auth, then click Authorize and paste the JWT."))
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }

    /** Redirects the site root to the API docs. */
    @Controller
    static class HomeRedirect {
        @GetMapping("/")
        public String home() {
            return "redirect:/swagger-ui.html";
        }
    }
}
