package br.com.unisenai.smartrent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Garantias estaticas do formulario de relato e do gesto de sacudir (nao ha framework de teste de interface no projeto). */
class ReportarBugEstaticoTest {

    private static final Path STATIC = Path.of("src/main/resources/static");

    private static String ler(String arquivo) throws IOException {
        return Files.readString(STATIC.resolve(arquivo));
    }

    @Test
    @DisplayName("CT1299 - Toda pagina do site (menos a de redirecionamento) carrega o formulario de relato, para o gesto funcionar em qualquer tela")
    void paginasCarregamOFormulario() throws IOException {
        try (Stream<Path> arquivos = Files.list(STATIC)) {
            for (Path p : arquivos.filter(f -> f.toString().endsWith(".html")).toList()) {
                String nome = p.getFileName().toString();
                boolean tem = Files.readString(p).contains("src=\"/js/reportar-bug.js\"");
                if (nome.equals("index.html")) {
                    assertFalse(tem, "index so redireciona");
                } else {
                    assertTrue(tem, nome + " precisa carregar /js/reportar-bug.js");
                }
            }
        }
    }

    @Test
    @DisplayName("CT1300 - Formulario: so caminho da pagina (sem query), sem cookie nem gravacao de tela, texto dinamico por textContent, nao roda em iframe")
    void formularioPrivadoESeguro() throws IOException {
        String js = ler("js/reportar-bug.js");
        assertTrue(js.contains("global.top !== global.self"), "nao roda dentro do iframe do mapa de calor");
        assertTrue(js.contains("global.location.pathname"));
        for (String proibido : List.of("location.search", "location.href", "location.hash", "document.cookie", "getDisplayMedia", "eval(")) {
            assertFalse(js.contains(proibido), "o formulario nao pode usar " + proibido);
        }
        assertTrue(js.contains("textContent = u && u.nome"), "o nome de quem enviou entra por textContent, nunca como HTML");
        assertTrue(js.contains("Number(id)"), "o numero do relato e forcado a numero antes de ir ao HTML");
    }

    @Test
    @DisplayName("CT1310 - Captura de tela: biblioteca servida pelo proprio site, nunca em paginas com dados pessoais ou conversas, campos de texto cobertos, previa com opcao de nao anexar")
    void capturaDeTelaRespeitaAPrivacidade() throws IOException {
        String js = ler("js/reportar-bug.js");
        assertTrue(Files.exists(STATIC.resolve("js/vendor/html2canvas.min.js")), "biblioteca vendorizada (sem CDN de terceiros)");
        assertTrue(js.contains("'/js/vendor/html2canvas.min.js'"));
        assertFalse(js.contains("cdn"), "nada de CDN externa no formulario");
        for (String pagina : List.of("smartchat", "login", "cadastro", "perfil", "comunicados", "verificar-email", "confirmar-email", "cancelar-exclusao")) {
            assertTrue(js.contains(pagina), pagina + " nao pode ser capturada");
        }
        assertTrue(js.contains("SEM_CAPTURA.test(global.location.pathname)"));
        assertTrue(js.contains("cobrirCampos(d)"), "os campos de texto saem cobertos, so no clone");
        assertTrue(js.contains("id=\"srbAnexar\" checked") && js.contains("anexar && anexar.checked"), "a pessoa ve a previa e pode desmarcar");
        assertTrue(js.contains("capturarTela().then"), "a foto e tirada antes de o formulario existir");
    }

    @Test
    @DisplayName("CT1301 - Gesto: iOS pede permissao so por toque, ha opcao de desligar, vibra ao abrir e respeita quem prefere menos movimento")
    void gestoRespeitaAPessoa() throws IOException {
        String js = ler("js/reportar-bug.js");
        assertTrue(js.contains("DeviceMotionEvent.requestPermission"));
        assertTrue(js.contains("smartrent.shake"));
        assertTrue(js.contains("=== 'off'"), "a pessoa pode desligar o gesto");
        assertTrue(js.contains("navigator.vibrate"));
        assertTrue(js.contains("prefers-reduced-motion"));
        assertTrue(js.contains("role', 'dialog'") && js.contains("aria-modal"), "acessivel: dialogo modal");
        assertTrue(js.contains("'Escape'"), "Esc fecha");
    }

    @Test
    @DisplayName("CT1302 - Aba Bugs do admin: todo texto do relato entra escapado e a triagem usa PATCH no endpoint de admin")
    void abaDeBugsSegura() throws IOException {
        String js = ler("js/admin.js");
        for (String campo : List.of("b.descricao", "b.pagina", "b.autorNome", "b.autorEmail", "b.userAgent", "b.notaAdmin", "b.tratadoPor")) {
            assertTrue(js.contains("esc(" + campo), campo + " precisa passar por esc()");
        }
        assertTrue(js.contains("'bg-slate-100 text-slate-600'") && js.contains("esc(texto) + '</span>'"), "os rotulos de situacao e tipo passam por esc() dentro de etiqueta()");
        assertTrue(js.contains("Api.patch('/api/admin/bugs/'"));
        assertTrue(js.contains("function detalheBug") && js.contains("data-bug=\"' + i + '\" tabindex=\"0\" role=\"button\""), "o relato inteiro abre o detalhe (mouse e teclado)");
        assertTrue(js.contains("'/captura'") && js.contains("Authorization"), "a imagem so e lida com o token do admin");
        assertTrue(js.contains("URL.revokeObjectURL"));
        assertTrue(ler("admin.html").contains("id=\"aba-bugs\""));
    }
}
