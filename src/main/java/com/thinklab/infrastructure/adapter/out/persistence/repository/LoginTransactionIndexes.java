package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.thinklab.application.config.FederationProperties;
import com.thinklab.kit.data.DeclaredIndexes;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** The indexes of the collection, which the kit creates at startup (kit ADR-012). A login that was not finished in time disappears by itself. */
@Singleton
public class LoginTransactionIndexes implements DeclaredIndexes {

    private final FederationProperties properties;

    public LoginTransactionIndexes(FederationProperties properties) {
        this.properties = properties;
    }

    @Override
    public String collection() {
        return LoginTransactionMongoRepositoryAdapter.COLLECTION_NAME;
    }

    @Override
    public List<IndexModel> indexes() {
        return List.of(
                new IndexModel(Indexes.ascending("createdAt"),
                        new IndexOptions().name("createdAt_1_ttl").expireAfter(properties.getTransactionTtlSeconds(), TimeUnit.SECONDS)));
    }
}
