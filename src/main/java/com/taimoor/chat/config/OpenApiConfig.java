package com.taimoor.chat.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@SecurityScheme(name = "ApiKeyAuth", type = SecuritySchemeType.APIKEY,
        in = io.swagger.v3.oas.annotations.enums.SecuritySchemeIn.HEADER,
        paramName = "X-API-Key",
        description = "Shared API key, sent as the X-API-Key header.")
@OpenAPIDefinition(
        info = @Info(title = "Real-Time Chat API",
                version = "1.0.0",
                description = "Chat rooms, live WebSocket (STOMP) messaging, presence, "
                        + "typing indicators, reactions, search and admin stats."),
        security = @SecurityRequirement(name = "ApiKeyAuth"))
public class OpenApiConfig {
}
