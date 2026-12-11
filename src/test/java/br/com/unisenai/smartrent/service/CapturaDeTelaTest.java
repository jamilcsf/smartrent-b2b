package br.com.unisenai.smartrent.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** A captura de tela vem do navegador, entao nada dela e confiado: so JPEG/PNG de verdade, com teto de bytes e de pixels. */
class CapturaDeTelaTest {

    static String imagem(String formato, int w, int h, boolean ruido) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(37, 99, 235, 200));
        g.fillRect(0, 0, w, h);
        g.dispose();
        if (ruido) {
            Random r = new Random(7);
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) img.setRGB(x, y, r.nextInt() | 0xFF000000);
        }
        BufferedImage saida = formato.equals("jpg") ? converter(img) : img;
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        ImageIO.write(saida, formato, b);
        return Base64.getEncoder().encodeToString(b.toByteArray());
    }

    private static BufferedImage converter(BufferedImage a) {
        BufferedImage rgb = new BufferedImage(a.getWidth(), a.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.drawImage(a, 0, 0, null);
        g.dispose();
        return rgb;
    }

    @Test
    @DisplayName("CT1305 - JPEG e PNG validos (com ou sem prefixo data:) saem como JPEG novo; PNG transparente ganha fundo branco")
    void aceitaImagensValidas() throws Exception {
        CapturaDeTela.Resultado jpg = CapturaDeTela.normalizar("data:image/jpeg;base64," + imagem("jpg", 360, 640, false));
        assertNotNull(jpg);
        assertEquals(360, jpg.largura());
        assertEquals(640, jpg.altura());
        assertEquals((byte) 0xFF, jpg.jpeg()[0]);
        assertEquals((byte) 0xD8, jpg.jpeg()[1]);
        CapturaDeTela.Resultado png = CapturaDeTela.normalizar(imagem("png", 100, 80, false));
        assertNotNull(png, "sem prefixo tambem vale");
        assertNotNull(ImageIO.read(new ByteArrayInputStream(png.jpeg())));
    }

    @Test
    @DisplayName("CT1306 - Recusa o que nao e imagem: texto, HTML, SVG, GIF, base64 quebrado, prefixo de outro tipo e tipo mentido pelo prefixo")
    void recusaOQueNaoEImagem() throws Exception {
        assertNull(CapturaDeTela.normalizar(null));
        assertNull(CapturaDeTela.normalizar("   "));
        assertNull(CapturaDeTela.normalizar("isto nao e base64!!"));
        assertNull(CapturaDeTela.normalizar(Base64.getEncoder().encodeToString("<script>alert(1)</script>".getBytes())));
        assertNull(CapturaDeTela.normalizar("data:image/svg+xml;base64," + Base64.getEncoder().encodeToString("<svg onload=alert(1)/>".getBytes())));
        assertNull(CapturaDeTela.normalizar("data:text/html;base64," + imagem("png", 10, 10, false)));
        assertNull(CapturaDeTela.normalizar("data:image/jpeg;base64," + Base64.getEncoder().encodeToString("GIF89a....".getBytes())));
        assertNull(CapturaDeTela.normalizar(imagem("gif", 20, 20, false)), "GIF nao entra");
    }

    @Test
    @DisplayName("CT1307 - Tetos: arquivo acima de 500 KB e imagem acima de 4 milhoes de pixels ou 4000 px de lado sao recusados antes de decodificar")
    void tetos() throws Exception {
        assertNull(CapturaDeTela.normalizar(imagem("png", 700, 700, true)), "ruido puro passa de 500 KB");
        assertNull(CapturaDeTela.normalizar(imagem("png", 4001, 10, false)), "lado acima de 4000");
        assertNull(CapturaDeTela.normalizar(imagem("png", 2100, 2000, false)), "mais de 4 milhoes de pixels");
        assertNotNull(CapturaDeTela.normalizar(imagem("png", 2000, 2000, false)), "exatamente 4 milhoes passa");
    }
}
