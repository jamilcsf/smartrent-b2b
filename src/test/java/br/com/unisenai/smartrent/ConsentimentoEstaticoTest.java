package br.com.unisenai.smartrent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Garantias estaticas do aceite de cookies (nao ha framework de teste de interface no projeto). */
class ConsentimentoEstaticoTest {

    private static final Path STATIC = Path.of("src/main/resources/static");

    private static String ler(String arquivo) throws IOException {
        return Files.readString(STATIC.resolve(arquivo));
    }

    @Test
    @DisplayName("CT1280 - Toda pagina medida carrega o aceite de cookies antes do coletor")
    void paginasCarregamOAceiteAntesDoColetor() throws IOException {
        try (Stream<Path> arquivos = Files.list(STATIC)) {
            List<Path> paginas = arquivos.filter(p -> p.toString().endsWith(".html")).toList();
            for (Path p : paginas) {
                String html = Files.readString(p);
                int coletor = html.indexOf("src=\"/js/telemetria.js\"");
                if (coletor < 0) {
                    continue;
                }
                int aceite = html.indexOf("src=\"/js/consentimento.js\" defer");
                assertTrue(aceite >= 0 && aceite < coletor,
                        p.getFileName() + " precisa carregar /js/consentimento.js antes do coletor");
            }
        }
    }

    @Test
    @DisplayName("CT1281 - Sem aceite nao ha metrica: o coletor consulta o consentimento ao registrar e ao enviar, e apaga o id ao recusar")
    void coletorDependeDoAceite() throws IOException {
        String js = ler("js/telemetria.js");
        assertTrue(js.contains("permiteMetricas()"));
        assertTrue(js.contains("function registrar(evento) {\n    if (!permitido()) { return; }")
                || js.contains("function registrar(evento) {\r\n    if (!permitido()) { return; }"));
        assertTrue(js.contains("if (!permitido() || !fila.length) { return; }"));
        assertTrue(js.contains("consentimento:mudou"));
        assertTrue(js.contains("sessionStorage.removeItem"), "recusar apaga o identificador da aba");
        assertFalse(js.contains("var SESSAO = sessao();"), "o identificador nao nasce antes do aceite");
    }

    @Test
    @DisplayName("CT1282 - Faixa: aceitar e recusar com o mesmo destaque, saiba mais, link para mudar de ideia, sem nada marcado de antemao")
    void faixaOfereceEscolhaEquivalente() throws IOException {
        String js = ler("js/consentimento.js");
        assertTrue(js.contains("class=\"cons-btn cons-escolha\" data-cons=\"aceitar\""));
        assertTrue(js.contains("class=\"cons-btn cons-escolha\" data-cons=\"recusar\""));
        assertTrue(js.contains("data-cons=\"detalhes\""));
        assertTrue(js.contains("Preferências de cookies"));
        assertTrue(js.contains("TODO(juridico)"), "os textos continuam provisorios");
        assertTrue(js.contains("doNotTrack") && js.contains("globalPrivacyControl"), "o sinal do navegador vale como recusa");
        assertTrue(js.contains("global.top !== global.self"), "a faixa nao aparece dentro do mapa de calor");
        assertFalse(js.contains("document.cookie"), "a escolha fica no armazenamento do navegador, sem criar cookie");
        assertFalse(js.contains("fetch("), "a escolha nao sai do navegador");
        assertTrue(Files.exists(STATIC.resolve("css/consentimento.css")));
    }
}
