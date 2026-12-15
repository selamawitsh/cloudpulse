package com.cloudpulse.common;

import java.time.Instant;
import java.util.List;

/** The JSON shape of every error response. */
public record ApiError(Instant timestamp, int status, String error, String message, List<FieldDetail> details) {

    public record FieldDetail(String field, String message) {
    }
}
