package br.com.delivery.despacho.config;

import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Capa do Swagger do Despacho (/swagger-ui.html): é a porta de entrada da Logística para as
 * outras equipes, então explica quem chama o quê antes da lista de rotas.
 */
@Configuration
public class OpenApiConfig {

    public static final String TAG_PEDIDOS = "1. Pedidos (Equipe 3)";
    public static final String TAG_ACOMPANHAMENTO = "2. Acompanhamento do pedido (fronts)";
    public static final String TAG_LOGISTICA = "3. Uso interno da Logística (entregador e admin)";

    static final String REPOSITORIO = "https://github.com/Glauco-Siq/IS_delivery_logistica";

    @Bean
    OpenAPI despachoOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("Despacho - Equipe 4 (Logística)")
                .version("v1")
                .description("""
                    Calcula o frete, aloca um entregador para o pedido e acompanha a entrega.
                    É o único serviço da Logística que as outras equipes precisam chamar.

                    **Quem chama o quê**
                    - **Pedidos (Equipe 3)**: `POST /api/v1/fretes/calcular` no checkout e
                      `POST /api/v1/despachos` quando o pedido é aprovado. Se o pedido for cancelado
                      depois, `PATCH /api/v1/despachos/{id}/cancelar`.
                    - **Fronts (tela do pedido)**: `GET /api/v1/despachos/rastreio?pedido_id=...`.

                    **Regras gerais**
                    - Nenhuma dessas rotas exige token. No rastreio, o `Authorization` do cliente é
                      opcional: com ele a resposta inclui a última posição do entregador.
                    - JSON em camelCase; os nomes em snake_case (`pedido_id`, `cliente_id`,
                      `restaurante_id`, `endereco_origem`, `endereco_destino`) também são aceitos.
                    - Erros sempre no formato `{"erro": true, "mensagem": "..."}`.
                    - Valores em centavos e distâncias em metros; datas em ISO 8601 (UTC).
                    - Mande `X-Correlation-Id` para achar a sua chamada nos nossos logs (opcional;
                      sem ele geramos um e devolvemos no mesmo header).
                    - No Render o serviço dorme quando fica parado: a primeira chamada pode levar
                      até 1 minuto.
                    """))
            .externalDocs(new ExternalDocumentation()
                .description("Repositório da Logística (README com o contrato completo)")
                .url(REPOSITORIO))
            .addTagsItem(new Tag().name(TAG_PEDIDOS)
                .description("Chamadas do serviço de Pedidos: frete no checkout e despacho na aprovação."))
            .addTagsItem(new Tag().name(TAG_ACOMPANHAMENTO)
                .description("Tela de acompanhamento do pedido: status, entregador, progresso e previsão."))
            .addTagsItem(new Tag().name(TAG_LOGISTICA)
                .description("Usadas pelo front da Logística (entregador e admin). Outras equipes não precisam chamar."))
            .addTagsItem(new Tag().name("Saude")
                .description("Verificação de que o serviço está no ar."));
    }
}
