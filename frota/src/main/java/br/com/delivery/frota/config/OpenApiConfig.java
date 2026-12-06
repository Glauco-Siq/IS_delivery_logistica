package br.com.delivery.frota.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI frotaOpenApi() {
        return new OpenAPI()
            .components(new Components().addSecuritySchemes("bearer", new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("Access token de usuario emitido pelo Auth (Identidade); validado online no RBAC.")))
            .info(new Info()
            .title("Frota - Equipe 4 (Logistica)")
            .version("v1")
            .description("""
                Cadastro e disponibilidade de entregadores.
                Erros sempre no formato {"erro": true, "mensagem": "..."}; datas em ISO 8601 (UTC).
                Status do entregador: disponivel, ocupado, inativo."""));
    }
}
