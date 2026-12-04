package br.com.unisenai.smartrent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/** A interface nao pode prometer o que o prototipo nao faz (relatorio de auditoria de 03/12/2026). */
class AvisosDoPrototipoEstaticoTest {

    private static final Path RECURSOS = Path.of("src/main/resources");

    private static String texto(String chave) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(RECURSOS.resolve("textos-pendentes-juridico.properties"), StandardCharsets.UTF_8)) {
            p.load(r);
        }
        return p.getProperty(chave);
    }

    @Test
    @DisplayName("CT1283 - Pagamento: a tela diz que e simulado, que nao ha cobranca real e o que Confirmada significa")
    void pagamentoSimulado() throws IOException {
        String js = Files.readString(RECURSOS.resolve("static/js/reservar.js"));
        assertTrue(js.contains("Ambiente acadêmico — pagamento simulado."));
        assertTrue(js.contains("Nenhuma cobrança financeira real é feita"));
        assertTrue(js.contains("nenhum dado de cartão ou de conta bancária é pedido"));
        assertTrue(js.contains("“Confirmada” indica aprovação pelo ambiente de simulação"));
    }

    @Test
    @DisplayName("CT1284 - Exclusao de dados: o pedido avisa que a execucao ainda nao existe e mantem o prazo de analise")
    void exclusaoNaoExecutada() throws IOException {
        String modal = texto("perfil.exclusao.modal.texto");
        assertTrue(modal.contains("a execução da exclusão ou da anonimização ainda não está implementada"));
        assertTrue(String.format(modal, 48).contains("48 horas"));
    }

    @Test
    @DisplayName("CT1285 - Assistente: mascarar contatos nao garante anonimizacao; nao inserir dado sensivel, senha ou informacao confidencial")
    void limiteDoMascaramento() throws IOException {
        String aviso = texto("assistente.aviso");
        assertTrue(aviso.contains("isso não garante anonimização"));
        assertTrue(aviso.contains("dados sensíveis, senhas ou informações confidenciais"));
        assertTrue(aviso.contains("As respostas podem errar"));
    }
}
