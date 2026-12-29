package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.Filters;
import com.mongodb.reactivestreams.client.MongoCollection;
import com.thinklab.domain.model.LoginTransaction;
import com.thinklab.domain.repository.LoginTransactionRepository;
import com.thinklab.infrastructure.adapter.out.persistence.entity.LoginTransactionDocument;
import com.thinklab.kit.data.ServiceDatabase;
import jakarta.inject.Singleton;
import reactor.core.publisher.Mono;

/**
 * MongoDB Reactive Repository Adapter for the sign-ins in flight. {@code consume} is a single {@code findOneAndDelete}: reading and
 * deleting are one atomic step, so a callback replayed (or raced) by anyone finds nothing the second time. The TTL index
 * ({@link LoginTransactionIndexes}) removes the transactions nobody came back for.
 */
@Singleton
public class LoginTransactionMongoRepositoryAdapter implements LoginTransactionRepository {

    static final String COLLECTION_NAME = "login_transactions";
    private final ServiceDatabase database;

    public LoginTransactionMongoRepositoryAdapter(ServiceDatabase database) {
        this.database = database;
    }

    private MongoCollection<LoginTransactionDocument> collection() {
        return database.collection(COLLECTION_NAME, LoginTransactionDocument.class);
    }

    @Override
    public Mono<Void> save(LoginTransaction transaction) {
        return Mono.from(collection().insertOne(LoginTransactionDocument.fromDomain(transaction))).then();
    }

    @Override
    public Mono<LoginTransaction> consume(String state) {
        return Mono.from(collection().findOneAndDelete(Filters.eq("_id", state))).map(LoginTransactionDocument::toDomain);
    }
}
