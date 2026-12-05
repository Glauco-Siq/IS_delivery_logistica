package br.com.delivery.frota.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI frotaOpenApi() {
        return new OpenAPI().info(new Info()
            .title("Frota - Equipe 4 (Logistica)")
            .version("v1")
            .description("""
                Cadastro e disponibilidade de entregadores.
                Erros sempre no formato {"erro": true, "mensagem": "..."}; datas em ISO 8601 (UTC).
                Status do entregador: disponivel, ocupado, inativo."""));
    }
}
