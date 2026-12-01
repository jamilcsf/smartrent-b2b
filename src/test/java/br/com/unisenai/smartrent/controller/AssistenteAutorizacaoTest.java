package br.com.unisenai.smartrent.controller;

import br.com.unisenai.smartrent.config.SecurityConfig;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.PapelUsuario;
import br.com.unisenai.smartrent.repository.UsuarioRepository;
import br.com.unisenai.smartrent.security.JwtAuthenticationFilter;
import br.com.unisenai.smartrent.security.JwtService;
import br.com.unisenai.smartrent.service.assistente.AssistenteMercadoService;
import br.com.unisenai.smartrent.service.erro.LimiteExcedidoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** O assistente e so para gestor e admin; cliente e visitante nao chegam ao servico. */
@WebMvcTest(AssistenteController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class AssistenteAutorizacaoTest {

    private static final String BASE = "/api/gestor/assistente";

    @Autowired private MockMvc mockMvc;
    @MockBean private AssistenteMercadoService servico;
    @MockBean private JwtService jwtService;
    @MockBean private UsuarioRepository usuarioRepository;

    @BeforeEach
    void usuarios() {
        login("token-cliente", 1L, PapelUsuario.CLIENTE);
        login("token-gestor", 2L, PapelUsuario.ANFITRIAO);
    }

    private void login(String token, Long id, PapelUsuario papel) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setEmail(token + "@smartrent.dev");
        u.setPapel(papel);
        u.setAtivo(true);
        when(jwtService.emailDoTokenOuNull(token)).thenReturn(u.getEmail());
        when(usuarioRepository.findByEmail(u.getEmail())).thenReturn(Optional.of(u));
    }

    private static MockHttpServletRequestBuilder pergunta() {
        return post(BASE + "/perguntas").contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"oi\"}");
    }

    @Test
    @DisplayName("CT1262 - Visitante 401 e cliente 403 em ler, perguntar e apagar")
    void semPapel() throws Exception {
        for (var pedido : new MockHttpServletRequestBuilder[]{get(BASE), pergunta(), delete(BASE)}) {
            mockMvc.perform(pedido).andExpect(status().isUnauthorized());
        }
        for (var pedido : new MockHttpServletRequestBuilder[]{get(BASE), pergunta(), delete(BASE)}) {
            mockMvc.perform(pedido.header("Authorization", "Bearer token-cliente")).andExpect(status().isForbidden());
        }
        verifyNoInteractions(servico);
    }

    @Test
    @DisplayName("CT1263 - Gestor le, pergunta e apaga; limite excedido vira 429")
    void gestor() throws Exception {
        mockMvc.perform(get(BASE).header("Authorization", "Bearer token-gestor")).andExpect(status().isOk());
        mockMvc.perform(pergunta().header("Authorization", "Bearer token-gestor")).andExpect(status().isOk());
        verify(servico).perguntar(any(), eq("oi"));
        mockMvc.perform(delete(BASE).header("Authorization", "Bearer token-gestor")).andExpect(status().isNoContent());

        when(servico.perguntar(any(), any())).thenThrow(new LimiteExcedidoException("devagar"));
        mockMvc.perform(pergunta().header("Authorization", "Bearer token-gestor")).andExpect(status().isTooManyRequests());
    }
}
