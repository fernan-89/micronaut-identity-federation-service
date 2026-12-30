package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.thinklab.domain.model.FederatedLink.LinkStatus;
import com.thinklab.kit.data.DeclaredIndexes;
import jakarta.inject.Singleton;
import org.bson.Document;

import java.util.List;

/**
 * The indexes of the collection, which the kit creates at startup (kit ADR-012). An identity belongs to one user, and a user to one
 * identity, among the links that are active.
 */
@Singleton
public class FederatedLinkIndexes implements DeclaredIndexes {

    static final String SUBJECT = "organisationId_1_issuer_1_subject_1_active";
    static final String USER = "organisationId_1_issuer_1_userId_1_active";

    @Override
    public String collection() {
        return FederatedLinkMongoRepositoryAdapter.COLLECTION_NAME;
    }

    @Override
    public List<IndexModel> indexes() {
        return List.of(
                new IndexModel(Indexes.ascending("organisationId", "issuer", "subject"),
                        new IndexOptions().name(SUBJECT).unique(true).partialFilterExpression(new Document("status", LinkStatus.ACTIVE.name()))),
                new IndexModel(Indexes.ascending("organisationId", "issuer", "userId"),
                        new IndexOptions().name(USER).unique(true).partialFilterExpression(new Document("status", LinkStatus.ACTIVE.name()))),
                FederatedLinkMongoRepositoryAdapter.NEWEST_FIRST.index("organisationId"));
    }
}
