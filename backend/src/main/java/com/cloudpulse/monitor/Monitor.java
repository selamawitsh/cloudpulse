package com.cloudpulse.monitor;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One row of the "monitors" table, plus the rules for changing it. */
@Entity
@Table(name = "monitors")
public class Monitor {

    public enum Status { PENDING, UP, DOWN, PAUSED }

    public enum Method { GET, HEAD }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID userId;
    private String name;
    private String url;

    @Enumerated(EnumType.STRING)
    private Method httpMethod = Method.GET;

    private int expectedStatusCode = 200;
    private int intervalSeconds = 60;
    private int timeoutSeconds = 10;

    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;

    private int consecutiveFailures = 0;
    private int consecutiveSuccesses = 0;
    private Instant nextCheckAt;
    private Instant lastCheckedAt;
    private Instant createdAt;
    private Instant updatedAt;

    protected Monitor() {
        // required by JPA
    }

    public Monitor(UUID userId, String name, String url, Method httpMethod,
                   int expectedStatusCode, int intervalSeconds, int timeoutSeconds) {
        this.userId = userId;
        updateConfig(name, url, httpMethod, expectedStatusCode, intervalSeconds, timeoutSeconds);
        restartChecking();
    }

    public void updateConfig(String name, String url, Method httpMethod,
                             int expectedStatusCode, int intervalSeconds, int timeoutSeconds) {
        this.name = name;
        this.url = url;
        this.httpMethod = httpMethod;
        this.expectedStatusCode = expectedStatusCode;
        this.intervalSeconds = intervalSeconds;
        this.timeoutSeconds = timeoutSeconds;
    }

    /** Start from a clean slate: the worker will check it right away. */
    public void restartChecking() {
        this.status = Status.PENDING;
        this.consecutiveFailures = 0;
        this.consecutiveSuccesses = 0;
        this.nextCheckAt = Instant.now();
    }

    public void pause() {
        this.status = Status.PAUSED;
        this.nextCheckAt = null; // the worker skips paused monitors
    }

    public void resume() {
        if (this.status == Status.PAUSED) {
            restartChecking();
        }
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getName() { return name; }
    public String getUrl() { return url; }
    public Method getHttpMethod() { return httpMethod; }
    public int getExpectedStatusCode() { return expectedStatusCode; }
    public int getIntervalSeconds() { return intervalSeconds; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public Status getStatus() { return status; }
    public Instant getNextCheckAt() { return nextCheckAt; }
    public Instant getLastCheckedAt() { return lastCheckedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
