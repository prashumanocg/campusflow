package com.campusflow.common;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(title = "CampusFlow API", version = "1.0.0", description = """
                Backend for a VIT campus events platform. Log in, then paste the access token into "Authorize".

                Any endpoint can also return 400 VALIDATION_FAILED, 401 UNAUTHENTICATED or 403 FORBIDDEN. \
                Every error body has a `code` field."""),
        security = @SecurityRequirement(name = "bearer"))
@SecurityScheme(name = "bearer", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class OpenApiConfig {
}
