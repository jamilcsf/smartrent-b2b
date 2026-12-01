package br.com.unisenai.smartrent.security;

import jakarta.persistence.Converter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Cifra da coluna {@code assistente_mensagens.texto} (AAD = o nome da coluna). */
@Component
@Converter
public class AssistenteTextoConverter extends TextoCifradoConverter {

    public static final String CONTEXTO = "assistente_mensagens.texto";

    public AssistenteTextoConverter(ObjectProvider<CifraCampo> cifra) {
        super(cifra, CONTEXTO);
    }
}
