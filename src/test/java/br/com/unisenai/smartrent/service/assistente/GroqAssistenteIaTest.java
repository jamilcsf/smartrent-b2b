package br.com.unisenai.smartrent.service.assistente;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GroqAssistenteIaTest {

    private static final String BASE = "https://groq.teste/v1";

    private MockRestServiceServer servidor;
    private RestClient cliente;

    @BeforeEach
    void preparar() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        servidor = MockRestServiceServer.bindTo(builder).build();
        cliente = builder.build();
    }

    private GroqAssistenteIa ia(String chave) {
        return new GroqAssistenteIa(cliente, new ObjectMapper(), chave, "llama-teste");
    }

    @Test
    @DisplayName("CT1260 - Envia regras com o contexto, o historico em ordem e a pergunta; devolve o texto")
    void conversa() {
        servidor.expect(requestTo(BASE + "/chat/completions"))
                .andExpect(header("Authorization", "Bearer chave"))
                .andExpect(jsonPath("$.messages.length()").value(4))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[1].role").value("user"))
                .andExpect(jsonPath("$.messages[2].role").value("assistant"))
                .andExpect(jsonPath("$.messages[3].content").value("E agora?"))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("SOMENTE"),
                        org.hamcrest.Matchers.containsString("DADOS-DE-TESTE"))))
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"content\":\"Resposta.\"}}]}",
                        MediaType.APPLICATION_JSON));

        String r = ia("chave").responder("DADOS-DE-TESTE", List.of(
                new AssistenteIa.Turno(true, "antes"), new AssistenteIa.Turno(false, "ok")), "E agora?");

        assertEquals("Resposta.", r);
        servidor.verify();
    }

    @Test
    @DisplayName("CT1261 - Sem chave nem tenta; falha HTTP, resposta vazia ou ilegivel viram indisponivel")
    void indisponivel() {
        servidor.expect(ExpectedCount.never(), requestTo(BASE + "/chat/completions"));
        assertThrows(AssistenteIa.IaIndisponivelException.class, () -> ia("").responder("c", List.of(), "p"));
        servidor.verify();

        for (var resposta : List.of(withStatus(HttpStatus.SERVICE_UNAVAILABLE),
                withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON),
                withSuccess("nao e json", MediaType.APPLICATION_JSON))) {
            servidor.reset();
            servidor.expect(requestTo(BASE + "/chat/completions")).andRespond(resposta);
            assertThrows(AssistenteIa.IaIndisponivelException.class, () -> ia("chave").responder("c", List.of(), "p"));
        }
    }
}
