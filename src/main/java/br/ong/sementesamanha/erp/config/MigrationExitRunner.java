package br.ong.sementesamanha.erp.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Encerra a aplicacao com codigo 0 imediatamente apos a conclusao do Flyway
 * quando executada em modo isolado de migration (ECS RunTask).
 */
@Component
@ConditionalOnProperty(name = "app.migration-only", havingValue = "true")
public class MigrationExitRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MigrationExitRunner.class);

    private final ConfigurableApplicationContext context;

    public MigrationExitRunner(ConfigurableApplicationContext context) {
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Migrations Flyway concluidas com sucesso em modo migration-only. Encerrando processo.");
        int exitCode = SpringApplication.exit(context, () -> 0);
        System.exit(exitCode);
    }
}
