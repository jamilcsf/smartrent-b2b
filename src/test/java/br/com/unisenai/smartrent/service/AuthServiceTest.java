package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.dto.AuthResponse;
import br.com.unisenai.smartrent.dto.CadastroRequest;
import br.com.unisenai.smartrent.dto.LoginRequest;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.PapelUsuario;
import br.com.unisenai.smartrent.repository.UsuarioRepository;
import br.com.unisenai.smartrent.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private VerificacaoEmailService verificacao;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void preparar() {
        // Encoder real: o teste precisa provar que a senha vira hash de fato.
        passwordEncoder = new BCryptPasswordEncoder();
        authService = new AuthService(usuarioRepository, passwordEncoder, jwtService, verificacao);
        // O servico real grava a data; o mock imita isso para os testes enxergarem o efeito.
        lenient().doAnswer(i -> {
            ((Usuario) i.getArgument(0)).setEmailVerificadoEm(java.time.Instant.now());
            return null;
        }).when(verificacao).marcarVerificado(any(Usuario.class));
    }

    private Usuario usuarioComSenha(String senha) {
        Usuario u = new Usuario();
        u.setId(1L);
        u.setNome("Ana Beatriz Rocha");
        u.setEmail("ana@smartrent.dev");
        u.setSenhaHash(passwordEncoder.encode(senha));
        u.setPapel(PapelUsuario.ANFITRIAO);
        u.setAtivo(true);
        return u;
    }

    @Test
    @DisplayName("CT19 - Cadastro deve gravar a senha como hash, nunca em texto puro")
    void deveGravarSenhaComoHash() {
        when(usuarioRepository.findByEmail("ana@smartrent.dev")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        when(jwtService.gerarToken(any())).thenReturn("token-ficticio");

        authService.cadastrar(new CadastroRequest(
                "Ana Beatriz Rocha", "ana@smartrent.dev", "senhaSegura123", "senhaSegura123", null));

        ArgumentCaptor<Usuario> capturado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(capturado.capture());
        Usuario salvo = capturado.getValue();

        assertNotEquals("senhaSegura123", salvo.getSenhaHash());
        assertTrue(passwordEncoder.matches("senhaSegura123", salvo.getSenhaHash()));
        assertEquals(PapelUsuario.CLIENTE, salvo.getPapel(), "sem perfil, o cadastro e de menor privilegio");
        assertTrue(salvo.isAtivo());
    }

    @Test
    @DisplayName("Verificacao - Cadastro por senha pede o link de verificacao e a conta nasce sem e-mail verificado")
    void cadastroPedeLinkDeVerificacao() {
        when(usuarioRepository.findByEmail(any())).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        when(jwtService.gerarToken(any())).thenReturn("token-ficticio");

        authService.cadastrar(new CadastroRequest("Ana", "ana@smartrent.dev", "senhaSegura123", "senhaSegura123", null));

        ArgumentCaptor<Usuario> capturado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(capturado.capture());
        assertFalse(capturado.getValue().isEmailVerificado());
        verify(verificacao).enviarLink(eq(capturado.getValue()), any());
    }

    @Test
    @DisplayName("Verificacao - Login pelo Google (e-mail ja verificado la) marca a conta como verificada, nova ou existente")
    void googleMarcaComoVerificado() {
        Usuario existente = usuarioComSenha("qualquer");
        when(usuarioRepository.findByEmail("ana@smartrent.dev")).thenReturn(Optional.of(existente));
        when(jwtService.gerarToken(any())).thenReturn("token-ficticio");
        authService.entrarComGoogle("ana@smartrent.dev", "Ana");
        verify(verificacao).marcarVerificado(existente);

        when(usuarioRepository.findByEmail("nova@smartrent.dev")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        authService.entrarComGoogle("nova@smartrent.dev", "Nova", "CLIENTE", true);
        ArgumentCaptor<Usuario> novo = ArgumentCaptor.forClass(Usuario.class);
        verify(verificacao, times(2)).marcarVerificado(novo.capture());
        assertEquals("nova@smartrent.dev", novo.getAllValues().get(1).getEmail());
    }

    @Test
    @DisplayName("CT19b - Cadastro com perfil GESTOR cria ANFITRIAO; perfil desconhecido nunca vira ADMIN")
    void deveMapearPerfilParaPapel() {
        when(usuarioRepository.findByEmail(any())).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        when(jwtService.gerarToken(any())).thenReturn("token-ficticio");

        authService.cadastrar(new CadastroRequest(
                "Gestor", "g@smartrent.dev", "senhaSegura123", "senhaSegura123", null, "GESTOR"));
        authService.cadastrar(new CadastroRequest(
                "Esperto", "e@smartrent.dev", "senhaSegura123", "senhaSegura123", null, "ADMIN"));

        ArgumentCaptor<Usuario> capturado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository, times(2)).save(capturado.capture());
        assertEquals(PapelUsuario.ANFITRIAO, capturado.getAllValues().get(0).getPapel());
        assertEquals(PapelUsuario.CLIENTE, capturado.getAllValues().get(1).getPapel());
    }

    @Test
    @DisplayName("CT20 - Cadastro deve normalizar o e-mail para minúsculas")
    void deveNormalizarEmail() {
        when(usuarioRepository.findByEmail("ana@smartrent.dev")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        when(jwtService.gerarToken(any())).thenReturn("token-ficticio");

        authService.cadastrar(new CadastroRequest(
                "Ana", "  Ana@SmartRent.DEV  ", "senhaSegura123", "senhaSegura123", null));

        ArgumentCaptor<Usuario> capturado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(capturado.capture());
        assertEquals("ana@smartrent.dev", capturado.getValue().getEmail());
    }

    @Test
    @DisplayName("CT21 - Cadastro deve recusar senha e confirmação diferentes")
    void deveRecusarConfirmacaoDivergente() {
        var req = new CadastroRequest("Ana", "ana@smartrent.dev", "senhaSegura123", "outraCoisa456", null);

        var erro = assertThrows(IllegalArgumentException.class, () -> authService.cadastrar(req));

        assertEquals("As senhas não conferem.", erro.getMessage());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("CT22 - Cadastro deve recusar e-mail já existente")
    void deveRecusarEmailDuplicado() {
        when(usuarioRepository.findByEmail("ana@smartrent.dev"))
                .thenReturn(Optional.of(usuarioComSenha("qualquer")));

        var req = new CadastroRequest("Ana", "ana@smartrent.dev", "senhaSegura123", "senhaSegura123", null);

        assertThrows(AuthService.EmailJaCadastradoException.class, () -> authService.cadastrar(req));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("CT23 - Login deve emitir token quando a senha confere")
    void deveAutenticarComSenhaCorreta() {
        when(usuarioRepository.findByEmail("ana@smartrent.dev"))
                .thenReturn(Optional.of(usuarioComSenha("senhaSegura123")));
        when(jwtService.gerarToken(any())).thenReturn("token-valido");
        when(jwtService.getValidadeSegundos()).thenReturn(86400L);

        AuthResponse r = authService.autenticar(new LoginRequest("ana@smartrent.dev", "senhaSegura123", null));

        assertEquals("token-valido", r.token());
        assertEquals("ana@smartrent.dev", r.usuario().email());
    }

    @Test
    @DisplayName("CT24 - Login deve recusar senha errada sem revelar qual campo falhou")
    void deveRecusarSenhaErrada() {
        when(usuarioRepository.findByEmail("ana@smartrent.dev"))
                .thenReturn(Optional.of(usuarioComSenha("senhaSegura123")));

        var erro = assertThrows(AuthService.CredenciaisInvalidasException.class,
                () -> authService.autenticar(new LoginRequest("ana@smartrent.dev", "errada", null)));

        assertEquals("E-mail ou senha inválidos.", erro.getMessage());
    }

    @Test
    @DisplayName("CT25 - Login de e-mail inexistente deve dar a mesma mensagem da senha errada")
    void deveRecusarEmailInexistenteComMesmaMensagem() {
        when(usuarioRepository.findByEmail("ninguem@smartrent.dev")).thenReturn(Optional.empty());

        var erro = assertThrows(AuthService.CredenciaisInvalidasException.class,
                () -> authService.autenticar(new LoginRequest("ninguem@smartrent.dev", "qualquer", null)));

        // Mensagem idêntica à da senha errada: distinguir permitiria descobrir
        // quais e-mails estão cadastrados.
        assertEquals("E-mail ou senha inválidos.", erro.getMessage());
    }

    @Test
    @DisplayName("CT36 - Google: e-mail novo cria conta CLIENTE com senha aleatória")
    void googleDeveCriarContaNova() {
        when(usuarioRepository.findByEmail("nova@smartrent.dev")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        when(jwtService.gerarToken(any())).thenReturn("token-g");

        authService.entrarComGoogle("  Nova@SmartRent.DEV ", "Nova Pessoa", "CLIENTE", true);

        ArgumentCaptor<Usuario> capturado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(capturado.capture());
        Usuario salvo = capturado.getValue();
        assertEquals("nova@smartrent.dev", salvo.getEmail());
        assertEquals("Nova Pessoa", salvo.getNome());
        assertEquals(PapelUsuario.CLIENTE, salvo.getPapel());
        assertTrue(salvo.getSenhaHash().startsWith("$2"), "deve ser um hash BCrypt");
        assertTrue(salvo.isEmailVerificado(), "o Google so entrega e-mail ja verificado");
    }

    @Test
    @DisplayName("CT36b - Google: e-mail sem conta e sem tipo de acesso exige passar pelo cadastro")
    void googleSemContaESemPerfilDeveExigirCadastro() {
        when(usuarioRepository.findByEmail("nova@smartrent.dev")).thenReturn(Optional.empty());

        assertThrows(AuthService.CadastroNecessarioException.class,
                () -> authService.entrarComGoogle("nova@smartrent.dev", "Nova", null, true));
        verify(usuarioRepository, org.mockito.Mockito.never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Termos - cadastro por senha sem o aceite dos termos deve ser recusado e registrar a versao quando aceito")
    void cadastroExigeAceiteDosTermos() {
        var semAceite = new CadastroRequest("Ana", "ana@smartrent.dev", "senhaSegura123", "senhaSegura123", null, null, false);
        assertThrows(IllegalArgumentException.class, () -> authService.cadastrar(semAceite));
        var semCampo = new CadastroRequest("Ana", "ana@smartrent.dev", "senhaSegura123", "senhaSegura123", null, null, null);
        assertThrows(IllegalArgumentException.class, () -> authService.cadastrar(semCampo));
        verify(usuarioRepository, org.mockito.Mockito.never()).save(any(Usuario.class));

        when(usuarioRepository.findByEmail("ana@smartrent.dev")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        when(jwtService.gerarToken(any())).thenReturn("token");
        authService.cadastrar(new CadastroRequest("Ana", "ana@smartrent.dev", "senhaSegura123", "senhaSegura123", null, null, true));
        ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(salvo.capture());
        assertEquals("1.0", salvo.getValue().getTermosVersao());
        assertTrue(salvo.getValue().getTermosAceitosEm() != null);
    }

    @Test
    @DisplayName("Termos - Google: conta nova sem aceite dos termos deve ser recusada")
    void googleContaNovaExigeAceiteDosTermos() {
        when(usuarioRepository.findByEmail("nova@smartrent.dev")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> authService.entrarComGoogle("nova@smartrent.dev", "Nova", "CLIENTE", false));
        verify(usuarioRepository, org.mockito.Mockito.never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("CT37 - Google: e-mail já cadastrado entra na conta existente, sem duplicar")
    void googleDeveEntrarEmContaExistente() {
        Usuario existente = usuarioComSenha("qualquer");
        when(usuarioRepository.findByEmail("ana@smartrent.dev")).thenReturn(Optional.of(existente));
        when(jwtService.gerarToken(any())).thenReturn("token-g");

        AuthResponse r = authService.entrarComGoogle("ana@smartrent.dev", "Outro Nome");

        assertEquals("token-g", r.token());
        assertEquals("Ana Beatriz Rocha", r.usuario().nome());
        // so o proprio usuario e regravado (e-mail passa a verificado); nenhuma conta nova
        verify(usuarioRepository, times(1)).save(existente);
        assertTrue(existente.isEmailVerificado());
    }

    @Test
    @DisplayName("CT38 - Google: conta inativa deve ser recusada")
    void googleDeveRecusarContaInativa() {
        Usuario inativo = usuarioComSenha("qualquer");
        inativo.setAtivo(false);
        when(usuarioRepository.findByEmail("ana@smartrent.dev")).thenReturn(Optional.of(inativo));

        assertThrows(AuthService.CredenciaisInvalidasException.class,
                () -> authService.entrarComGoogle("ana@smartrent.dev", "Ana"));
    }

    @Test
    @DisplayName("CT26 - Login deve recusar usuário inativo")
    void deveRecusarUsuarioInativo() {
        Usuario inativo = usuarioComSenha("senhaSegura123");
        inativo.setAtivo(false);
        when(usuarioRepository.findByEmail("ana@smartrent.dev")).thenReturn(Optional.of(inativo));

        assertThrows(AuthService.CredenciaisInvalidasException.class,
                () -> authService.autenticar(new LoginRequest("ana@smartrent.dev", "senhaSegura123", null)));
    }
}
