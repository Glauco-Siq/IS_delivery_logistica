package br.com.delivery.frota.config;

import br.com.delivery.frota.integracoes.RbacClient;
import br.com.delivery.frota.seguranca.RespostaErroJson;
import br.com.delivery.frota.seguranca.ValidacaoTokenFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

/**
 * RNF-07: rotas da Frota protegidas por token JWT validado no RBAC (Equipe 1).
 *
 * <p>{@code frota.seguranca.exigir-token} (variável FROTA_EXIGIR_TOKEN, padrão true):
 * com true, toda rota /api/** exige token; com false, chamadas sem token continuam aceitas
 * (o Despacho ainda chama a Frota sem token), mas quem envia token é validado e limitado
 * pelo seu papel do mesmo jeito.
 */
@Slf4j
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, RbacClient rbacClient,
                                    @Value("${frota.seguranca.exigir-token:true}") boolean exigirToken) throws Exception {
        if (!exigirToken) {
            log.warn("Frota: FROTA_EXIGIR_TOKEN=false - chamadas sem token sao aceitas nas rotas /api/**");
        }
        http
            .csrf(csrf -> csrf.disable())
            // CORS antes do filtro de token: o preflight do navegador (OPTIONS) nao leva token
            .cors(Customizer.withDefaults())
            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable())
            .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h.frameOptions(f -> f.sameOrigin()))
            .addFilterBefore(new ValidacaoTokenFilter(rbacClient), AnonymousAuthenticationFilter.class)
            .exceptionHandling(erros -> erros
                .authenticationEntryPoint((request, response, ex) -> RespostaErroJson.escrever(response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Token de acesso ausente. Envie o header Authorization: Bearer <token>"))
                .accessDeniedHandler((request, response, ex) -> RespostaErroJson.escrever(response,
                    HttpServletResponse.SC_FORBIDDEN, "Acesso negado")))
            .authorizeHttpRequests(auth -> {
                if (exigirToken) {
                    auth.requestMatchers("/api/**").authenticated();
                }
                auth.anyRequest().permitAll();
            });
        return http.build();
    }
}
