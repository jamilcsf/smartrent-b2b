package br.com.unisenai.locanas.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Armazenamento e limites de tamanho das midias (locanas.midia.*). Os
 * limites de quantidade (14 imagens, 2 videos) e de duracao (1:30 por video) sao
 * regra de produto e ficam no codigo (MidiaService); o tamanho e o processamento
 * dos videos tem a propria configuracao em {@link VideoProperties}.
 */
@ConfigurationProperties(prefix = "locanas.midia")
public record MidiaProperties(
        @DefaultValue("./dados/midias") String diretorio,
        @DefaultValue("10") long tamanhoMaxImagemMb,
        @DefaultValue("100") long tamanhoMaxVideoMb) {
}
