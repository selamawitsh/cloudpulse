package com.cloudpulse.monitor;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Optional fields fall back to the defaults from our requirements. */
public record MonitorRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 2048) String url,
        Monitor.Method httpMethod,
        @Min(100) @Max(599) Integer expectedStatusCode,
        @Min(30) @Max(3600) Integer intervalSeconds,
        @Min(1) @Max(60) Integer timeoutSeconds) {

    public Monitor.Method methodOrDefault() {
        return httpMethod == null ? Monitor.Method.GET : httpMethod;
    }

    public int expectedStatusOrDefault() {
        return expectedStatusCode == null ? 200 : expectedStatusCode;
    }

    public int intervalOrDefault() {
        return intervalSeconds == null ? 60 : intervalSeconds;
    }

    public int timeoutOrDefault() {
        return timeoutSeconds == null ? 10 : timeoutSeconds;
    }
}
