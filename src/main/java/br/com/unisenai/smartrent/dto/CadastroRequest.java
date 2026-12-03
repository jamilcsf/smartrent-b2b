package br.com.unisenai.smartrent.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados de cadastro. A confirmacao tambem e conferida no servidor. */
public record CadastroRequest(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres.")
        String nome,

        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 150, message = "O e-mail deve ter no máximo 150 caracteres.")
        String email,

        @NotBlank(message = "A senha é obrigatória.")
        @Size(min = 8, message = "A senha deve ter ao menos 8 caracteres.")
        String senha,

        @NotBlank(message = "Confirme a senha.")
        String confirmacaoSenha,

        /** Token do reCAPTCHA; validado no servidor antes de criar a conta. */
        String captchaToken,

        /** "GESTOR" ou "CLIENTE". Ausente ou desconhecido vale CLIENTE (menor privilégio). */
        String perfil,

        /** Aceite dos Termos de Uso e Privacidade da plataforma; sem ele (true) a conta nao e criada. */
        Boolean aceiteTermos) {

    /** Construtores de conveniencia (testes e chamadas internas): ja trazem o aceite. */
    public CadastroRequest(String nome, String email, String senha, String confirmacaoSenha,
                           String captchaToken) {
        this(nome, email, senha, confirmacaoSenha, captchaToken, null, true);
    }

    public CadastroRequest(String nome, String email, String senha, String confirmacaoSenha,
                           String captchaToken, String perfil) {
        this(nome, email, senha, confirmacaoSenha, captchaToken, perfil, true);
    }
}
