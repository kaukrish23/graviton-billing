package com.graviton.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Top-level wrapper for the pricing input file.
 * Contains both service definitions and available credit packages.
 */
public class PricingInfo {

    @JsonProperty("services")
    private List<Service> services;

    @JsonProperty("packages")
    private List<CreditPackage> packages;

    public PricingInfo() {}

    public List<Service> getServices() {
        return services;
    }

    public List<CreditPackage> getPackages() {
        return packages;
    }
}
