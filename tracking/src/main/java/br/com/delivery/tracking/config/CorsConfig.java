package br.com.delivery.tracking.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS: deixa o front da Logística chamar o Tracking direto do navegador (o app do entregador
 * envia a posição e o acompanhamento lê a última posição).
 *
 * <p>As origens vêm de CORS_ORIGENS, separadas por vírgula (aceita padrões como
 * {@code https://*.onrender.com}). O padrão é o front rodando local ({@code npm run dev}).
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final List<String> origens;

    public CorsConfig(@Value("${cors.origens:http://localhost:5173,http://127.0.0.1:5173}") List<String> origens) {
        this.origens = origens.stream().map(String::trim).filter(o -> !o.isEmpty()).toList();
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
            .allowedOriginPatterns(origens.toArray(String[]::new))
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("Authorization", "Content-Type", "X-Correlation-Id")
            .exposedHeaders("X-Correlation-Id")
            .maxAge(600);
    }
}
