package br.com.unisenai.smartrent.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LembreteEdicaoLinkTest {

    @Test
    @DisplayName("O link do e-mail de lembrete usa o endereco publico do site (APP_BASE_URL)")
    void linkDoLembreteUsaAppBaseUrl() throws IOException {
        var ambiente = new StandardEnvironment();
        ambiente.getPropertySources().addFirst(
                new MapPropertySource("teste", Map.of("APP_BASE_URL", "https://site.exemplo")));
        ambiente.getPropertySources().addLast(new ResourcePropertySource("classpath:application.properties"));

        String expressao = Arrays.stream(LembreteEdicaoProcessador.class.getConstructors()[0].getParameters())
                .map(p -> p.getAnnotation(Value.class))
                .filter(v -> v != null)
                .findFirst().orElseThrow()
                .value();

        assertEquals("https://site.exemplo", ambiente.resolveRequiredPlaceholders(expressao));
    }
}
