package com.graviton.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.graviton.model.PricingInfo;
import com.graviton.model.PurchaseRecord;
import com.graviton.model.UsageRecord;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Parses input JSON files into typed model objects.
 *
 * Stateless — can be shared safely across threads.
 * Jackson ObjectMapper is thread-safe after configuration.
 */
public class InputParserService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Parses the pricing information file.
     *
     * Expected format:
     * {
     *   "services": [ { "serviceId": "S1", "creditsPerUsage": 1 }, ... ],
     *   "packages": [ { "packageId": "BASIC", "credits": 100, "priceUsd": 100.00 }, ... ]
     * }
     */
    public PricingInfo parsePricingFile(String filePath) throws IOException {
        return objectMapper.readValue(new File(filePath), PricingInfo.class);
    }

    /**
     * Parses the purchase information file.
     *
     * Expected format:
     * [
     *   { "customerId": "C1", "packageId": "BASIC", "timestamp": "2026-03-02T12:53:00.000Z" },
     *   ...
     * ]
     */
    public List<PurchaseRecord> parsePurchaseFile(String filePath) throws IOException {
        return objectMapper.readValue(new File(filePath), new TypeReference<List<PurchaseRecord>>() {});
    }

    /**
     * Parses the usage information file.
     *
     * Expected format:
     * [
     *   { "customerId": "C1", "serviceId": "S1", "timestamp": "2026-03-02T12:53:00.000Z" },
     *   ...
     * ]
     */
    public List<UsageRecord> parseUsageFile(String filePath) throws IOException {
        return objectMapper.readValue(new File(filePath), new TypeReference<List<UsageRecord>>() {});
    }
}
