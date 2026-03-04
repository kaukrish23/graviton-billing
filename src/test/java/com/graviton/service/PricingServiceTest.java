package com.graviton.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.graviton.model.PricingInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PricingService Tests")
class PricingServiceTest {

    private PricingService pricingService;

    @BeforeEach
    void setUp() throws Exception {
        pricingService = new PricingService();
        ObjectMapper mapper = new ObjectMapper();
        String json = """
                {
                  "services": [
                    {"serviceId":"S1","creditsPerUsage":1},
                    {"serviceId":"S2","creditsPerUsage":2},
                    {"serviceId":"S3","creditsPerUsage":3}
                  ],
                  "packages": [
                    {"packageId":"BASIC","credits":100,"priceUsd":100.0},
                    {"packageId":"STANDARD","credits":250,"priceUsd":225.0},
                    {"packageId":"PREMIUM","credits":500,"priceUsd":450.0}
                  ]
                }
                """;
        PricingInfo info = mapper.readValue(json, PricingInfo.class);
        pricingService.load(info);
    }

    @Test
    @DisplayName("Service S1 returns 1 credit per usage")
    void getCreditsForService_S1_returns1() {
        assertEquals(1, pricingService.getCreditsForService("S1"));
    }

    @Test
    @DisplayName("Service S2 returns 2 credits per usage")
    void getCreditsForService_S2_returns2() {
        assertEquals(2, pricingService.getCreditsForService("S2"));
    }

    @Test
    @DisplayName("Service S3 returns 3 credits per usage")
    void getCreditsForService_S3_returns3() {
        assertEquals(3, pricingService.getCreditsForService("S3"));
    }

    @Test
    @DisplayName("Unknown service throws IllegalArgumentException")
    void getCreditsForService_unknown_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> pricingService.getCreditsForService("S99"));
    }

    @Test
    @DisplayName("BASIC package returns 100 credits")
    void getCreditsForPackage_basic_returns100() {
        assertEquals(100, pricingService.getCreditsForPackage("BASIC"));
    }

    @Test
    @DisplayName("STANDARD package returns 250 credits")
    void getCreditsForPackage_standard_returns250() {
        assertEquals(250, pricingService.getCreditsForPackage("STANDARD"));
    }

    @Test
    @DisplayName("PREMIUM package returns 500 credits")
    void getCreditsForPackage_premium_returns500() {
        assertEquals(500, pricingService.getCreditsForPackage("PREMIUM"));
    }

    @Test
    @DisplayName("Unknown package throws IllegalArgumentException")
    void getCreditsForPackage_unknown_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> pricingService.getCreditsForPackage("ULTRA"));
    }

    @Test
    @DisplayName("findService returns Optional with correct service")
    void findService_knownService_returnsPresent() {
        assertTrue(pricingService.findService("S1").isPresent());
        assertEquals("S1", pricingService.findService("S1").get().getServiceId());
    }

    @Test
    @DisplayName("findService returns empty Optional for unknown service")
    void findService_unknownService_returnsEmpty() {
        assertTrue(pricingService.findService("GHOST").isEmpty());
    }

    @Test
    @DisplayName("Service and package counts are correct after load")
    void load_correctCounts() {
        assertEquals(3, pricingService.serviceCount());
        assertEquals(3, pricingService.packageCount());
    }
}
