package com.graviton.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents a single package purchase event by a customer.
 */
public class PurchaseRecord {

    @JsonProperty("customerId")
    private String customerId;

    @JsonProperty("packageId")
    private String packageId;

    @JsonProperty("timestamp")
    private String timestamp;

    public PurchaseRecord() {}

    public PurchaseRecord(String customerId, String packageId, String timestamp) {
        this.customerId = customerId;
        this.packageId = packageId;
        this.timestamp = timestamp;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getPackageId() {
        return packageId;
    }

    public String getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return "PurchaseRecord{customerId='" + customerId + "', packageId='" + packageId + "', timestamp='" + timestamp + "'}";
    }
}
