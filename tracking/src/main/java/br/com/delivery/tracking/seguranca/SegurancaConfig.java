package br.com.delivery.tracking.seguranca;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SegurancaConfig implements WebMvcConfigurer {

    private final AutenticacaoInterceptor interceptor;
    private final boolean exigirToken;

    public SegurancaConfig(AutenticacaoInterceptor interceptor,
                           @Value("${tracking.seguranca.exigir-token:true}") boolean exigirToken) {
        this.interceptor = interceptor;
        this.exigirToken = exigirToken;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // /api/v1/rastreios fica de fora: o Despacho chama essa rota sem token
        if (exigirToken) {
            registry.addInterceptor(interceptor).addPathPatterns("/api/v1/entregas/**");
        }
    }
}
