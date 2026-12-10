package com.example.approvalflow.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed-sample-data", havingValue = "true")
public class SampleDataSeeder implements ApplicationRunner {

    private final SampleDataLoader sampleDataLoader;

    public SampleDataSeeder(SampleDataLoader sampleDataLoader) {
        this.sampleDataLoader = sampleDataLoader;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        sampleDataLoader.seedIfEmpty();
    }
}
