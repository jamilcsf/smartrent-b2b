package br.com.unisenai.locanas.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TermoUsoTest {

    @Test
    @DisplayName("CT1286 - Termo do anunciante 1.2: conteudo de IA deve ser identificado, nao pode induzir a erro e segue sob responsabilidade do anunciante")
    void clausulaDeInteligenciaArtificial() {
        assertEquals("1.2", TermoUso.VERSAO);
        String texto = TermoUso.TEXTO;
        assertTrue(texto.contains("gerados ou substancialmente alterados por ferramentas de inteligência artificial"));
        assertTrue(texto.contains("deverão ser identificados como tais"));
        assertTrue(texto.contains("não poderão induzir o interessado a erro"));
        assertTrue(texto.contains("permanece responsável pela veracidade das informações"));
    }

    @Test
    @DisplayName("CT1287 - Termo do anunciante: contato so pelo Chat Locanas e itens numerados em sequencia")
    void contatoPeloSmartChat() {
        String texto = TermoUso.TEXTO;
        assertTrue(texto.contains("acontece pelo Chat Locanas"));
        assertFalse(texto.toLowerCase().contains("whatsapp"));
        for (int item = 1; item <= 7; item++) {
            assertTrue(texto.contains("\n" + item + ". ") || texto.startsWith(item + ". "), "falta o item " + item);
        }
        assertFalse(texto.contains("\n8. "));
    }
}
