package br.com.unisenai.locanas.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Liga os jobs agendados. Desligavel por locanas.jobs.habilitado=false. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "locanas.jobs.habilitado", havingValue = "true", matchIfMissing = true)
public class AgendamentoConfig {
}
