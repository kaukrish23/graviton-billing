package com.graviton.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents a Graviton service (S1, S2, S3) and its credit cost per usage.
 */
public class Service {

    @JsonProperty("serviceId")
    private String serviceId;

    @JsonProperty("creditsPerUsage")
    private int creditsPerUsage;

    public Service() {}

    public Service(String serviceId, int creditsPerUsage) {
        this.serviceId = serviceId;
        this.creditsPerUsage = creditsPerUsage;
    }

    public String getServiceId() {
        return serviceId;
    }

    public int getCreditsPerUsage() {
        return creditsPerUsage;
    }

    @Override
    public String toString() {
        return "Service{serviceId='" + serviceId + "', creditsPerUsage=" + creditsPerUsage + "}";
    }
}
