package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import com.mongodb.reactivestreams.client.MongoCollection;
import com.thinklab.domain.exception.DuplicateFederatedLinkException;
import com.thinklab.domain.exception.FederatedLinkNotFoundException;
import com.thinklab.domain.exception.InvalidLinkStatusException;
import com.thinklab.domain.model.AuditEntry;
import com.thinklab.domain.model.FederatedLink;
import com.thinklab.domain.model.FederatedLink.LinkStatus;
import com.thinklab.domain.repository.FederatedLinkRepository;
import com.thinklab.infrastructure.adapter.out.persistence.entity.AuditEntryDocument;
import com.thinklab.infrastructure.adapter.out.persistence.entity.FederatedLinkDocument;
import com.thinklab.infrastructure.adapter.out.persistence.entity.FederatedLinkDocument.FederatedLinkPersistenceMapper;
import com.thinklab.kit.data.ListOrder;
import com.thinklab.kit.data.MongoFailures;
import com.thinklab.kit.data.MongoPages;
import com.thinklab.kit.data.ServiceDatabase;
import com.thinklab.kit.page.Page;
import com.thinklab.kit.page.PageRequest;
import jakarta.inject.Singleton;
import org.bson.conversions.Bson;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

/**
 * MongoDB Reactive Repository Adapter for FederatedLinks. Every change is one atomic {@code $set} + {@code $push} that also appends
 * the audit entry. Two partial unique indexes over ACTIVE links ({@link FederatedLinkIndexes}) keep an external identity to one
 * user and a user to one identity per issuer, while any number of REVOKED links stay as history.
 */
@Singleton
public class FederatedLinkMongoRepositoryAdapter implements FederatedLinkRepository {

    static final String COLLECTION_NAME = "federated_links";
    static final ListOrder<FederatedLinkDocument> NEWEST_FIRST = ListOrder.descending("createdAt", FederatedLinkDocument::getCreatedAt, FederatedLinkDocument::getId);
    private final ServiceDatabase database;

    public FederatedLinkMongoRepositoryAdapter(ServiceDatabase database) {
        this.database = database;
    }

    private MongoCollection<FederatedLinkDocument> collection() {
        return database.collection(COLLECTION_NAME, FederatedLinkDocument.class);
    }

    @Override
    public Mono<FederatedLink> create(FederatedLink link) {
        return Mono.from(collection().insertOne(FederatedLinkPersistenceMapper.toDocument(link)))
                .map(result -> link)
                .onErrorMap(e -> MongoFailures.isDuplicateKey(e, FederatedLinkIndexes.SUBJECT)
                                || MongoFailures.isDuplicateKey(e, FederatedLinkIndexes.USER),
                        e -> new DuplicateFederatedLinkException("This identity, or this user, is already linked."));
    }

    @Override
    public Mono<FederatedLink> findById(UUID id, UUID organisationId) {
        return Mono.from(collection().find(Filters.and(Filters.eq("_id", id), Filters.eq("organisationId", organisationId))).first()).map(FederatedLinkPersistenceMapper::toDomain);
    }

    @Override
    public Mono<FederatedLink> findActive(UUID organisationId, String issuer, String subject) {
        Bson filter = Filters.and(Filters.eq("organisationId", organisationId), Filters.eq("issuer", issuer), Filters.eq("subject", subject),
                Filters.eq("status", LinkStatus.ACTIVE.name()));
        return Mono.from(collection().find(filter).first()).map(FederatedLinkPersistenceMapper::toDomain);
    }

    @Override
    public Mono<Page<FederatedLink>> findAllByOrganisationId(UUID organisationId, LinkStatus status, PageRequest part) {
        Bson filter = status == null
                ? Filters.eq("organisationId", organisationId)
                : Filters.and(Filters.eq("organisationId", organisationId), Filters.eq("status", status.name()));
        return MongoPages.read(collection(), filter, NEWEST_FIRST, part, "auditTrail").map(page -> page.map(FederatedLinkPersistenceMapper::toDomain));
    }

    @Override
    public Mono<Void> updateStatus(UUID id, LinkStatus status, AuditEntry auditEntry) {
        Bson update = Updates.combine(Updates.set("status", status.name()), Updates.set("updatedAt", Instant.now()),
                Updates.push("auditTrail", AuditEntryDocument.fromDomain(auditEntry)));
        return executeGuarded(id, auditEntry.fromStatus(), update);
    }

    /** A guarded write (platform race audit): only if the federated link still has the status the caller read, the {@code fromStatus} of the audit entry. */
    private Mono<Void> executeGuarded(UUID id, Object fromStatus, Bson update) {
        Bson filter = Filters.and(Filters.eq("_id", id), Filters.eq("status", String.valueOf(fromStatus)));
        return Mono.from(collection().updateOne(filter, update))
                .flatMap(result -> {
                    if (result.getMatchedCount() > 0) {
                        return Mono.<Void>empty();
                    }
                    return Mono.from(collection().countDocuments(Filters.eq("_id", id)))
                            .flatMap(count -> count == 0
                                    ? Mono.<Void>error(new FederatedLinkNotFoundException("Federated link " + id + " could not be found."))
                                    : Mono.<Void>error(new InvalidLinkStatusException(
                                            "The federated link was changed by someone else while this change was being recorded; read it again and retry.")));
                });
    }
}
