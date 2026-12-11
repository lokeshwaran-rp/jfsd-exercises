package com.example.approvalflow.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Seeds sample JSON collections once the application is ready without blocking startup if MongoDB is offline.
 */
@Component
@ConditionalOnProperty(name = "app.seed-sample-data", havingValue = "true")
public class SampleDataSeeder {

    private static final Logger log = LoggerFactory.getLogger(SampleDataSeeder.class);

    private final SampleDataLoader sampleDataLoader;

    public SampleDataSeeder(SampleDataLoader sampleDataLoader) {
        this.sampleDataLoader = sampleDataLoader;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void seedOnReady() {
        Thread seederThread = new Thread(() -> {
            try {
                sampleDataLoader.seedIfEmpty();
            } catch (Exception ex) {
                log.warn("Skipping startup sample data seed (MongoDB unavailable): {}", ex.getMessage());
            }
        }, "sample-data-seeder");
        seederThread.setDaemon(true);
        seederThread.start();
    }
}
