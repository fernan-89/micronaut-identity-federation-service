package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.thinklab.kit.data.DeclaredIndexes;
import jakarta.inject.Singleton;

import java.util.List;

/** The indexes of the collection, which the kit creates at startup (kit ADR-012). An organisation has one identity provider. */
@Singleton
public class IdentityProviderIndexes implements DeclaredIndexes {

    static final String ORGANISATION = "organisationId_1";

    @Override
    public String collection() {
        return IdentityProviderMongoRepositoryAdapter.COLLECTION_NAME;
    }

    @Override
    public List<IndexModel> indexes() {
        return List.of(
                new IndexModel(Indexes.ascending("organisationId"), new IndexOptions().name(ORGANISATION).unique(true)));
    }
}
