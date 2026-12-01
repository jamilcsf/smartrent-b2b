package br.com.unisenai.smartrent.controller;

import br.com.unisenai.smartrent.config.SecurityConfig;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.PapelUsuario;
import br.com.unisenai.smartrent.repository.UsuarioRepository;
import br.com.unisenai.smartrent.security.JwtAuthenticationFilter;
import br.com.unisenai.smartrent.security.JwtService;
import br.com.unisenai.smartrent.service.AlertaMercadoService;
import br.com.unisenai.smartrent.service.MercadoService;
import br.com.unisenai.smartrent.service.erro.AcessoOcultoException;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Os numeros de mercado e a previsao sao so para gestor e admin. */
@WebMvcTest(MercadoController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class MercadoAutorizacaoTest {

    private static final String PAINEL = "/api/gestor/mercado";
    private static final String PREVISAO = "/api/gestor/mercado/previsao?imovelId=7";

    @Autowired private MockMvc mockMvc;
    @MockBean private MercadoService servico;
    @MockBean private AlertaMercadoService alertas;
    @MockBean private JwtService jwtService;
    @MockBean private UsuarioRepository usuarioRepository;

    @BeforeEach
    void usuarios() {
        login("token-cliente", 1L, PapelUsuario.CLIENTE);
        login("token-gestor", 2L, PapelUsuario.ANFITRIAO);
        login("token-admin", 3L, PapelUsuario.ADMIN);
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

    @Test
    @DisplayName("CT1230 - Visitante recebe 401 e cliente 403 no painel e na previsao")
    void semPapelDeGestor() throws Exception {
        for (String url : new String[]{PAINEL, PREVISAO, PAINEL + "/alertas"}) {
            mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(url).header("Authorization", "Bearer token-cliente")).andExpect(status().isForbidden());
        }
        verifyNoInteractions(servico, alertas);
    }

    @Test
    @DisplayName("CT1231 - Gestor e admin acessam; a estrategia padrao e MERCADO")
    void gestorEAdmin() throws Exception {
        mockMvc.perform(get(PAINEL).header("Authorization", "Bearer token-gestor")).andExpect(status().isOk());
        mockMvc.perform(get(PAINEL).header("Authorization", "Bearer token-admin")).andExpect(status().isOk());
        mockMvc.perform(get(PREVISAO).header("Authorization", "Bearer token-gestor")).andExpect(status().isOk());
        verify(servico).previsao(any(), eq(7L), eq(Estrategia.MERCADO));
        mockMvc.perform(get(PAINEL + "/alertas").header("Authorization", "Bearer token-gestor")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CT1232 - Imovel de outro gestor responde 404; estrategia desconhecida ou imovel ausente, 400")
    void recusas() throws Exception {
        when(servico.previsao(any(), eq(7L), any())).thenThrow(new AcessoOcultoException("Imóvel não encontrado."));
        mockMvc.perform(get(PREVISAO).header("Authorization", "Bearer token-gestor")).andExpect(status().isNotFound());
        mockMvc.perform(get(PREVISAO + "&estrategia=XYZ").header("Authorization", "Bearer token-gestor"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/gestor/mercado/previsao").header("Authorization", "Bearer token-gestor"))
                .andExpect(status().isBadRequest());
    }
}
