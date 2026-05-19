package com.pulsewatch.model;

public enum FailureType {
    NONE,
    HTTP_ERROR,
    TIMEOUT,
    SSL_EXPIRING,
    CONNECTION_FAILURE,
    CONTENT_MISMATCH,
    SLOW_RESPONSE
}
