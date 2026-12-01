package br.com.unisenai.smartrent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Garantias estaticas do front do assistente de mercado (nao ha framework de teste de interface). */
class AssistenteEstaticoTest {

    private static final Path STATIC = Path.of("src/main/resources/static");

    private static String ler(String arquivo) throws IOException {
        return Files.readString(STATIC.resolve(arquivo));
    }

    @Test
    @DisplayName("CT1264 - Pergunta e resposta entram so como texto; a resposta da IA e identificada")
    void semHtml() throws IOException {
        String js = ler("js/assistente.js");
        assertTrue(js.contains("textContent = texto"));
        assertFalse(js.contains("innerHTML"), "texto de usuario ou de IA nunca vira HTML");
        assertFalse(js.contains("insertAdjacentHTML") || js.contains("eval("));
        assertTrue(js.contains("Gerado por IA") && js.contains("Resposta automática do sistema"));
    }

    @Test
    @DisplayName("CT1265 - Item fixo comeca escondido, so aparece para gestor; aviso de envio a IA e limite no campo")
    void tela() throws IOException {
        String html = ler("smartchat.html");
        assertTrue(html.contains("id=\"btnAssistente\" class=\"hidden"));
        assertTrue(html.indexOf("id=\"btnAssistente\"") < html.indexOf("id=\"lista\""), "acima das conversas");
        assertTrue(html.contains("id=\"assAviso\" role=\"note\""));
        assertTrue(html.contains("id=\"assTexto\" rows=\"1\" maxlength=\"500\""));
        assertTrue(ler("js/assistente.js").contains("Auth.isGestor()"));
    }
}
