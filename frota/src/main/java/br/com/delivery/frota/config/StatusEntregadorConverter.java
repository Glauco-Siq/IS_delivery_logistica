package br.com.delivery.frota.config;

import br.com.delivery.frota.StatusEntregador;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Converte o {@code ?status=} da URL sem diferenciar maiúsculas:
 * aceita tanto {@code disponivel} (requisito) quanto {@code DISPONIVEL} (FrotaClient do Despacho).
 */
@Component
public class StatusEntregadorConverter implements Converter<String, StatusEntregador> {
    @Override
    public StatusEntregador convert(String source) {
        return StatusEntregador.fromValue(source);
    }
}
