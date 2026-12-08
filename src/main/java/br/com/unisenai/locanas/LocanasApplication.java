package br.com.unisenai.locanas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LocanasApplication {
    public static void main(String[] args) {
        SpringApplication.run(LocanasApplication.class, args);
    }
}
