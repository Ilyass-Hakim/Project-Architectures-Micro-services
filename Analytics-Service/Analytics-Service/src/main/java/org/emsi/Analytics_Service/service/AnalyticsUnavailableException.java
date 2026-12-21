package org.emsi.Analytics_Service.service;

public class AnalyticsUnavailableException extends RuntimeException {

    public AnalyticsUnavailableException() {
        super("Analytics are not available yet, Kafka Streams is not running");
    }
}
