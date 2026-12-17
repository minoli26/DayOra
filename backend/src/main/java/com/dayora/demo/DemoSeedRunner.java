package com.dayora.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/**
 * One-command demo reset (E00-11): start the app with {@code --demo-seed}, e.g.
 * {@code docker compose run --rm backend --demo-seed}. Migrations run first, the demo account is rebuilt and the
 * process exits.
 */
@Component
public class DemoSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoSeedRunner.class);

    private final DemoSeeder seeder;
    private final ConfigurableApplicationContext context;

    public DemoSeedRunner(DemoSeeder seeder, ConfigurableApplicationContext context) {
        this.seeder = seeder;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!args.containsOption("demo-seed")) {
            return;
        }
        DemoSeeder.SeedResult result = seeder.reset();
        log.info("Demo data ready ({}). Sign in as {} / {}", String.join(", ", result.contributors()),
                result.email(), result.password());
        System.exit(SpringApplication.exit(context, () -> 0));
    }
}
