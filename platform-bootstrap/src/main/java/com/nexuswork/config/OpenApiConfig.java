package com.nexuswork.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: Swagger UI에서 Bearer JWT 인증을 포함한 API 테스트를 수행할 수 있도록 OpenAPI 명세를 구성한다.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME = "bearerAuth";

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: OpenAPI 문서 메타데이터와 JWT 보안 스키마를 생성한다.
     */
    @Bean
    public OpenAPI nexusWorkOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("NexusWork API")
                        .version("v1")
                        .description("작업 이슈 트래킹과 지식 위키 협업을 양방향 그래프로 통합한 API"))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
                .components(new Components().addSecuritySchemes(
                        BEARER_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                ));
    }
}
