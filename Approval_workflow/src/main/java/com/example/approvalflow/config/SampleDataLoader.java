package com.example.approvalflow.config;

import org.bson.BsonArray;
import org.bson.BsonDocument;
import org.bson.BsonValue;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Loads Extended JSON sample collections into MongoDB while preserving $oid and $date BSON types.
 */
@Component
public class SampleDataLoader {

    private final MongoTemplate mongoTemplate;

    public SampleDataLoader(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public void seedIfEmpty() throws IOException {
        seedCollectionIfEmpty("users", "sample-data/users.json");
        seedCollectionIfEmpty("requests", "sample-data/requests.json");
    }

    public void reloadSampleData() throws IOException {
        mongoTemplate.dropCollection("users");
        mongoTemplate.dropCollection("requests");
        seedCollectionIfEmpty("users", "sample-data/users.json");
        seedCollectionIfEmpty("requests", "sample-data/requests.json");
    }

    private void seedCollectionIfEmpty(String collectionName, String classpathLocation) throws IOException {
        var collection = mongoTemplate.getDb().getCollection(collectionName, BsonDocument.class);
        if (collection.countDocuments() > 0) {
            return;
        }
        String json = new ClassPathResource(classpathLocation).getContentAsString(StandardCharsets.UTF_8);
        List<BsonDocument> documents = BsonArray.parse(json).stream()
                .map(BsonValue::asDocument)
                .toList();
        if (!documents.isEmpty()) {
            collection.insertMany(documents);
        }
    }
}
