package com.graviton.service;

import com.graviton.model.CreditPackage;
import com.graviton.model.PricingInfo;
import com.graviton.model.Service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stateless catalog service for services and credit packages.
 *
 * Loaded once at startup from the pricing input file.
 * All reads are concurrency-safe via ConcurrentHashMap.
 */
public class PricingService {

    private final Map<String, Service> serviceMap = new ConcurrentHashMap<>();
    private final Map<String, CreditPackage> packageMap = new ConcurrentHashMap<>();

    /**
     * Loads pricing data from the parsed PricingInfo file.
     * Should be called once at application startup.
     */
    public void load(PricingInfo pricingInfo) {
        if (pricingInfo.getServices() != null) {
            pricingInfo.getServices().forEach(s -> serviceMap.put(s.getServiceId(), s));
        }
        if (pricingInfo.getPackages() != null) {
            pricingInfo.getPackages().forEach(p -> packageMap.put(p.getPackageId(), p));
        }
    }

    /**
     * Looks up a service by ID.
     */
    public Optional<Service> findService(String serviceId) {
        return Optional.ofNullable(serviceMap.get(serviceId));
    }

    /**
     * Looks up a credit package by ID.
     */
    public Optional<CreditPackage> findPackage(String packageId) {
        return Optional.ofNullable(packageMap.get(packageId));
    }

    /**
     * Returns the number of credits consumed per usage of the given service.
     * Throws if the service is unknown — fail-fast principle.
     */
    public int getCreditsForService(String serviceId) {
        return findService(serviceId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown service: " + serviceId))
                .getCreditsPerUsage();
    }

    /**
     * Returns the number of credits granted by the given package.
     * Throws if the package is unknown — fail-fast principle.
     */
    public int getCreditsForPackage(String packageId) {
        return findPackage(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown package: " + packageId))
                .getCredits();
    }

    public int serviceCount()  { return serviceMap.size(); }
    public int packageCount()  { return packageMap.size(); }
}
