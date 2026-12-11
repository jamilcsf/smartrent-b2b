package br.com.unisenai.smartrent.controller;

import br.com.unisenai.smartrent.config.SecurityConfig;
import br.com.unisenai.smartrent.dto.BugDtos.BugCriado;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.PapelUsuario;
import br.com.unisenai.smartrent.repository.UsuarioRepository;
import br.com.unisenai.smartrent.security.JwtAuthenticationFilter;
import br.com.unisenai.smartrent.security.JwtService;
import br.com.unisenai.smartrent.service.BugService;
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

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Enviar relato e publico (visitante pode); a triagem sob /api/admin/bugs e so de ADMIN. */
@WebMvcTest({BugController.class, BugAdminController.class, TratadorDeErros.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class BugControllerTest {

    private static final String CORPO = "{\"descricao\":\"A tela fica branca ao reservar\",\"categoria\":\"FUNCIONAL\","
            + "\"origem\":\"SHAKE\",\"pagina\":\"/imovel.html\",\"largura\":390,\"altura\":844}";

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private BugService service;
    @MockBean
    private JwtService jwtService;
    @MockBean
    private UsuarioRepository usuarioRepository;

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
    @DisplayName("CT1296 - Enviar relato: visitante (sem token) consegue e o servico recebe usuario nulo; logado leva o proprio usuario")
    void enviar() throws Exception {
        when(service.registrar(any(), any(), any(), any())).thenReturn(new BugCriado(11L, true));
        mockMvc.perform(post("/api/bugs").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(11));
        verify(service).registrar(any(), eq(null), any(), any());
        mockMvc.perform(post("/api/bugs").header("Authorization", "Bearer token-cliente")
                .contentType(MediaType.APPLICATION_JSON).content(CORPO)).andExpect(status().isCreated());
        verify(service).registrar(any(), argThat(u -> u != null && u.getId() == 1L), any(), any());
    }

    @Test
    @DisplayName("CT1297 - Texto invalido volta 400 com a mensagem; envios demais voltam 429")
    void erros() throws Exception {
        when(service.registrar(any(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("Descreva o problema com pelo menos 10 caracteres."))
                .thenThrow(new LimiteExcedidoException("Muitos relatos."));
        mockMvc.perform(post("/api/bugs").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro").value("Descreva o problema com pelo menos 10 caracteres."));
        mockMvc.perform(post("/api/bugs").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("CT1298 - Triagem de relatos: visitante 401, cliente e gestor 403; so o admin chega ao servico")
    void soAdminTria() throws Exception {
        String[] rotas = {"/api/admin/bugs", "/api/admin/bugs/resumo", "/api/admin/bugs/4/captura"};
        for (String rota : rotas) {
            mockMvc.perform(get(rota)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(rota).header("Authorization", "Bearer token-cliente")).andExpect(status().isForbidden());
            mockMvc.perform(get(rota).header("Authorization", "Bearer token-gestor")).andExpect(status().isForbidden());
        }
        String corpo = "{\"status\":\"RESOLVIDO\",\"nota\":\"ok\"}";
        mockMvc.perform(patch("/api/admin/bugs/4").contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/admin/bugs/4").header("Authorization", "Bearer token-gestor")
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isForbidden());
        verifyNoInteractions(service);

        mockMvc.perform(get("/api/admin/bugs?status=NOVO&categoria=VISUAL&busca=tela").header("Authorization", "Bearer token-admin"))
                .andExpect(status().isOk());
        verify(service).listar(eq("tela"), eq("NOVO"), eq("VISUAL"), any(), any());
        mockMvc.perform(get("/api/admin/bugs/resumo").header("Authorization", "Bearer token-admin")).andExpect(status().isOk());
        mockMvc.perform(patch("/api/admin/bugs/4").header("Authorization", "Bearer token-admin")
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isOk());
        verify(service).tratar(eq(4L), any(), argThat(u -> u != null && u.getId() == 3L));

        when(service.captura(4L)).thenReturn(new byte[]{(byte) 0xFF, (byte) 0xD8, 1});
        mockMvc.perform(get("/api/admin/bugs/4/captura").header("Authorization", "Bearer token-admin"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Content-Security-Policy", "default-src 'none'; sandbox"));
    }
}
