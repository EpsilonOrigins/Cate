package com.epsilonorigins.cate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "runs")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Run {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 64)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "phase", nullable = false, length = 32)
    private RunPhase phase = RunPhase.PENDING;

    @Column(name = "host_namespace", length = 253)
    private String hostNamespace;

    @Column(name = "spec_json", nullable = false, columnDefinition = "TEXT")
    private String specJson;

    @Column(name = "release_status_json", columnDefinition = "TEXT")
    private String releaseStatusJson;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "ttl_seconds", nullable = false)
    private long ttlSeconds;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "ready_at")
    private Instant readyAt;

    @Column(name = "terminated_at")
    private Instant terminatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public Run(UUID id, String name, String specJson, long ttlSeconds) {
        this.id = id;
        this.name = name;
        this.specJson = specJson;
        this.ttlSeconds = ttlSeconds;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void touch() {
        this.updatedAt = Instant.now();
    }
}
