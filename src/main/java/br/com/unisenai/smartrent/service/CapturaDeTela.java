package br.com.unisenai.smartrent.service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Iterator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Valida e normaliza a captura de tela enviada pelo navegador. NADA do que chega e confiado: so entra JPEG ou PNG
 * (o tipo e conferido pelo CONTEUDO, nao pelo prefixo), com teto de bytes e de pixels (checados antes de decodificar,
 * contra bomba de descompressao), e o que sai e sempre um JPEG novo, sem metadados. Qualquer falha devolve vazio: a
 * captura e opcional e nunca derruba o relato.
 */
public final class CapturaDeTela {

    static final int MAX_BYTES = 500_000;
    static final int MAX_LADO = 4_000;
    static final long MAX_PIXELS = 4_000_000L;
    private static final Pattern PREFIXO = Pattern.compile("^data:image/(?:jpeg|jpg|png);base64,", Pattern.CASE_INSENSITIVE);

    public record Resultado(byte[] jpeg, int largura, int altura) {
    }

    private CapturaDeTela() {
    }

    /** @return a captura recodificada, ou {@code null} se ausente ou invalida */
    public static Resultado normalizar(String entrada) {
        if (entrada == null || entrada.isBlank()) {
            return null;
        }
        try {
            String b64 = entrada.strip();
            Matcher m = PREFIXO.matcher(b64);
            if (m.find()) {
                b64 = b64.substring(m.end());
            } else if (b64.startsWith("data:")) {
                return null; // outro tipo (svg, html, webp...)
            }
            if (b64.length() > MAX_BYTES / 3 * 4 + 8) {
                return null;
            }
            byte[] bytes = Base64.getDecoder().decode(b64);
            if (bytes.length == 0 || bytes.length > MAX_BYTES) {
                return null;
            }
            BufferedImage imagem = decodificar(bytes);
            if (imagem == null) {
                return null;
            }
            BufferedImage rgb = new BufferedImage(imagem.getWidth(), imagem.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            try {
                g.setColor(Color.WHITE); // PNG com transparencia vira fundo branco
                g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
                g.drawImage(imagem, 0, 0, null);
            } finally {
                g.dispose();
            }
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            if (!ImageIO.write(rgb, "jpg", saida)) {
                return null;
            }
            return new Resultado(saida.toByteArray(), rgb.getWidth(), rgb.getHeight());
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    private static BufferedImage decodificar(byte[] bytes) throws Exception {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (in == null) {
                return null;
            }
            Iterator<ImageReader> leitores = ImageIO.getImageReaders(in);
            if (!leitores.hasNext()) {
                return null;
            }
            ImageReader leitor = leitores.next();
            try {
                String formato = leitor.getFormatName().toLowerCase();
                if (!formato.equals("jpeg") && !formato.equals("png")) {
                    return null;
                }
                leitor.setInput(in, true, true);
                int w = leitor.getWidth(0);
                int h = leitor.getHeight(0);
                if (w < 1 || h < 1 || w > MAX_LADO || h > MAX_LADO || (long) w * h > MAX_PIXELS) {
                    return null;
                }
                return leitor.read(0);
            } finally {
                leitor.dispose();
            }
        }
    }
}
