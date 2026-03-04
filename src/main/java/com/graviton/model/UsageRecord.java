package com.graviton.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents a single service usage event by a customer.
 */
public class UsageRecord {

    @JsonProperty("customerId")
    private String customerId;

    @JsonProperty("serviceId")
    private String serviceId;

    @JsonProperty("timestamp")
    private String timestamp;

    public UsageRecord() {}

    public UsageRecord(String customerId, String serviceId, String timestamp) {
        this.customerId = customerId;
        this.serviceId = serviceId;
        this.timestamp = timestamp;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getServiceId() {
        return serviceId;
    }

    public String getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return "UsageRecord{customerId='" + customerId + "', serviceId='" + serviceId + "', timestamp='" + timestamp + "'}";
    }
}
