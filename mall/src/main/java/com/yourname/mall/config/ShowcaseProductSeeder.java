package com.yourname.mall.config;

import javax.sql.DataSource;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/** Seeds the catalog and its related business history only for an explicitly isolated showcase deployment. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShowcaseProductSeeder implements ApplicationRunner {
    private final DataSource dataSource;
    private final ShowcaseHistory history;

    @Value("${mall.demo.enabled:false}")
    private boolean demoEnabled;

    @Value("${mall.demo.seed-products:false}")
    private boolean seedProducts;

    @Override
    public void run(ApplicationArguments args) {
        if (!seedProducts) {
            return;
        }
        if (!demoEnabled) {
            throw new IllegalStateException(
                    "MALL_DEMO_SEED_PRODUCTS requires MALL_DEMO_ENABLED=true; refusing to seed a normal mall database.");
        }

        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.setSqlScriptEncoding("UTF-8");
        populator.addScript(new ClassPathResource("db/showcase-seed-products.sql"));
        populator.execute(dataSource);
        history.refresh();
        log.info("Showcase catalog seed applied (idempotent; legacy sample content upgraded; existing stock and nonzero sales preserved).");
    }
}
