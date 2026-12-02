package br.com.unisenai.smartrent.config;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A regiao do cliente S3 e configuravel: "auto" no R2 (padrao), a regiao do projeto no Supabase Storage. */
class MidiaR2ConfigTest {

    private static String regiaoDe(String regiao) {
        try (S3Client s3 = new MidiaR2Config().r2Client("http://localhost:9", "chave", "segredo", regiao)) {
            return s3.serviceClientConfiguration().region().id();
        }
    }

    @Test
    void usaARegiaoInformada() {
        assertEquals("us-east-1", regiaoDe("us-east-1"));
    }

    @Test
    void semRegiaoUsaAuto() {
        assertEquals("auto", regiaoDe(""));
        assertEquals("auto", regiaoDe("auto"));
    }
}
