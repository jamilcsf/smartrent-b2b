package br.com.unisenai.locanas.service.erro;

/** Operacao incompativel com o estado atual do anuncio (HTTP 409). */
public class TransicaoInvalidaException extends RuntimeException {
    public TransicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
