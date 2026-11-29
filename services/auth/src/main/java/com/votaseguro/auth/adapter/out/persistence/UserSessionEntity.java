package com.votaseguro.auth.adapter.out.persistence;

import com.votaseguro.auth.domain.model.ClientType;
import com.votaseguro.auth.domain.model.SessionEndReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_sessions")
public class UserSessionEntity {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "client_type", nullable = false, length = 20, updatable = false)
    private ClientType clientType;

    @Column(name = "device_label", length = 100, updatable = false)
    private String deviceLabel;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "end_reason", length = 20)
    private SessionEndReason endReason;

    protected UserSessionEntity() {
    }

    UserSessionEntity(UUID id, UUID accountId, ClientType clientType, String deviceLabel, Instant createdAt,
                      Instant lastSeenAt, Instant endedAt, SessionEndReason endReason) {
        this.id = id;
        this.accountId = accountId;
        this.clientType = clientType;
        this.deviceLabel = deviceLabel;
        this.createdAt = createdAt;
        this.lastSeenAt = lastSeenAt;
        this.endedAt = endedAt;
        this.endReason = endReason;
    }

    void update(Instant newLastSeenAt, Instant newEndedAt, SessionEndReason newEndReason) {
        lastSeenAt = newLastSeenAt;
        endedAt = newEndedAt;
        endReason = newEndReason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public ClientType getClientType() {
        return clientType;
    }

    public String getDeviceLabel() {
        return deviceLabel;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public SessionEndReason getEndReason() {
        return endReason;
    }
}
