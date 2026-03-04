package com.graviton.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents a purchasable credit package (Basic, Standard, Premium).
 */
public class CreditPackage {

    @JsonProperty("packageId")
    private String packageId;

    @JsonProperty("credits")
    private int credits;

    @JsonProperty("priceUsd")
    private double priceUsd;

    public CreditPackage() {}

    public CreditPackage(String packageId, int credits, double priceUsd) {
        this.packageId = packageId;
        this.credits = credits;
        this.priceUsd = priceUsd;
    }

    public String getPackageId() {
        return packageId;
    }

    public int getCredits() {
        return credits;
    }

    public double getPriceUsd() {
        return priceUsd;
    }

    @Override
    public String toString() {
        return "CreditPackage{packageId='" + packageId + "', credits=" + credits + ", priceUsd=" + priceUsd + "}";
    }
}
