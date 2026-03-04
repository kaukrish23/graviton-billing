package com.graviton.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.graviton.audit.AuditLogger;
import com.graviton.model.LedgerEntry;
import com.graviton.model.LedgerEntry.EntryType;
import com.graviton.model.PurchaseRecord;
import com.graviton.model.UsageRecord;
import com.graviton.repository.LedgerRepository;

@ExtendWith(MockitoExtension.class)
@DisplayName("BillingService Tests")
class BillingServiceTest {

    private LedgerRepository ledgerRepository;
    private PricingService pricingService;

    @Mock
    private AuditLogger auditLogger;

    private BillingService billingService;

    @BeforeEach
    void setUp() {
        ledgerRepository = new LedgerRepository();
        pricingService   = new PricingService();
        billingService   = new BillingService(ledgerRepository, pricingService, auditLogger);

        // Load a minimal pricing config
        // Use real objects for pricing
        pricingService.load(buildPricingInfo());
    }

    // ---- Purchase Tests -------------------------------------------------------

    @Test
    @DisplayName("Purchase adds credits to a new customer account")
    void purchase_newCustomer_addsCredits() {
        PurchaseRecord record = new PurchaseRecord("C1", "BASIC", "2026-03-02T13:10:00Z");

        LedgerEntry entry = billingService.processPurchase(record);

        assertEquals(EntryType.CREDIT_PURCHASE, entry.getEntryType());
        assertEquals("C1", entry.getCustomerId());
        assertEquals("BASIC", entry.getReferenceId());
        assertEquals(100, entry.getCreditsDelta());
        assertEquals(0, entry.getBalanceBefore());
        assertEquals(100, entry.getBalanceAfter());
    }

    @Test
    @DisplayName("Multiple purchases accumulate credits correctly")
    void purchase_multiplePackages_accumulatesCredits() {
        billingService.processPurchase(new PurchaseRecord("C1", "BASIC",    "2026-03-02T13:10:00Z"));
        billingService.processPurchase(new PurchaseRecord("C1", "STANDARD", "2026-03-02T13:10:00Z"));

        assertEquals(350, ledgerRepository.getCurrentBalance("C1"));
    }

    @Test
    @DisplayName("Purchase ledger entry is correctly appended to repository")
    void purchase_appendsEntryToLedger() {
        billingService.processPurchase(new PurchaseRecord("C1", "BASIC", "2026-03-02T13:10:00Z"));

        List<LedgerEntry> entries = ledgerRepository.getEntriesForCustomer("C1");
        assertEquals(1, entries.size());
        assertEquals(EntryType.CREDIT_PURCHASE, entries.get(0).getEntryType());
    }

    @Test
    @DisplayName("Purchase for unknown package throws IllegalArgumentException")
    void purchase_unknownPackage_throwsException() {
        PurchaseRecord record = new PurchaseRecord("C1", "NONEXISTENT", "2026-03-02T13:10:00Z");

        assertThrows(IllegalArgumentException.class, () -> billingService.processPurchase(record));
    }

    // ---- Usage Tests ----------------------------------------------------------

    @Test
    @DisplayName("Usage deducts correct credits from balance")
    void usage_sufficientCredits_deductsCredits() {
        billingService.processPurchase(new PurchaseRecord("C1", "BASIC", "2026-03-02T13:10:00Z"));
        UsageRecord usage = new UsageRecord("C1", "S2", "2026-03-02T13:10:00Z");

        LedgerEntry entry = billingService.processUsage(usage);

        assertEquals(EntryType.SERVICE_USAGE, entry.getEntryType());
        assertEquals(-2, entry.getCreditsDelta());
        assertEquals(100, entry.getBalanceBefore());
        assertEquals(98, entry.getBalanceAfter());
    }

    @Test
    @DisplayName("Usage is denied when customer has no credits")
    void usage_noCredits_returnsDenied() {
        UsageRecord usage = new UsageRecord("C_BROKE", "S1", "2026-03-02T13:10:00Z");

        LedgerEntry entry = billingService.processUsage(usage);

        assertEquals(EntryType.SERVICE_DENIED, entry.getEntryType());
        assertEquals(0, entry.getCreditsDelta());
        assertEquals(0, entry.getBalanceBefore());
        assertEquals(0, entry.getBalanceAfter());
    }

    @Test
    @DisplayName("Usage is denied when credits are insufficient for the service")
    void usage_insufficientCredits_returnsDenied() {
        billingService.processPurchase(new PurchaseRecord("C1", "BASIC", "2026-03-02T13:10:00Z"));

        // Use up 99 credits via S1 (1 credit each)
        for (int i = 0; i < 99; i++) {
            billingService.processUsage(new UsageRecord("C1", "S1", "2026-03-02T13:10:00Z"));
        }

        // 1 credit left — S3 costs 3 credits, should be denied
        LedgerEntry entry = billingService.processUsage(new UsageRecord("C1", "S3", "2026-03-02T13:10:00Z"));

        assertEquals(EntryType.SERVICE_DENIED, entry.getEntryType());
        assertEquals(1, entry.getBalanceBefore()); // still 1 credit
        assertEquals(1, entry.getBalanceAfter());  // unchanged after denial
    }

    @Test
    @DisplayName("Denial does not change customer balance")
    void usage_denial_doesNotMutateBalance() {
        billingService.processPurchase(new PurchaseRecord("C1", "BASIC", "2026-03-02T13:10:00Z"));
        // Exhaust all credits
        for (int i = 0; i < 100; i++) {
            billingService.processUsage(new UsageRecord("C1", "S1", "2026-03-02T13:10:00Z"));
        }
        assertEquals(0, ledgerRepository.getCurrentBalance("C1"));

        // Attempt further usage — should be denied without changing balance
        billingService.processUsage(new UsageRecord("C1", "S1", "2026-03-02T13:10:00Z"));
        assertEquals(0, ledgerRepository.getCurrentBalance("C1"));
    }

    @Test
    @DisplayName("Usage for unknown service throws IllegalArgumentException")
    void usage_unknownService_throwsException() {
        billingService.processPurchase(new PurchaseRecord("C1", "BASIC", "2026-03-02T13:10:00Z"));

        assertThrows(IllegalArgumentException.class,
                () -> billingService.processUsage(new UsageRecord("C1", "S_UNKNOWN", "2026-03-02T13:10:00Z")));
    }

    @Test
    @DisplayName("Denial is recorded as a ledger entry")
    void usage_denial_isRecordedInLedger() {
        billingService.processUsage(new UsageRecord("C_TEST", "S3", "2026-03-02T13:10:00Z"));

        List<LedgerEntry> entries = ledgerRepository.getEntriesForCustomer("C_TEST");
        assertEquals(1, entries.size());
        assertEquals(EntryType.SERVICE_DENIED, entries.get(0).getEntryType());
    }

    // ---- Ledger Integrity Tests -----------------------------------------------

    @Test
    @DisplayName("Ledger entries reflect correct before/after balances in sequence")
    void ledger_entriesHaveCorrectSequentialBalances() {
        billingService.processPurchase(new PurchaseRecord("C1", "BASIC", "2026-03-02T13:10:00Z"));
        billingService.processUsage(new UsageRecord("C1", "S1", "2026-03-02T13:10:00Z"));
        billingService.processUsage(new UsageRecord("C1", "S2", "2026-03-02T13:10:00Z"));
        billingService.processUsage(new UsageRecord("C1", "S3", "2026-03-02T13:10:00Z"));

        List<LedgerEntry> entries = ledgerRepository.getEntriesForCustomer("C1");
        assertEquals(4, entries.size());

        // Validate chain: each entry's balanceBefore == previous entry's balanceAfter
        for (int i = 1; i < entries.size(); i++) {
            assertEquals(entries.get(i - 1).getBalanceAfter(), entries.get(i).getBalanceBefore(),
                    "Ledger chain broken at entry index " + i);
        }
    }

    @Test
    @DisplayName("Multiple customers have isolated ledgers")
    void ledger_multipleCustomers_areIsolated() {
        billingService.processPurchase(new PurchaseRecord("C1", "BASIC",    "2026-03-02T13:10:00Z"));
        billingService.processPurchase(new PurchaseRecord("C2", "STANDARD", "2026-03-02T13:10:00Z"));
        billingService.processUsage(new UsageRecord("C1", "S3", "2024-01-01T10:00:00Z"));

        assertEquals(97,  ledgerRepository.getCurrentBalance("C1")); // 100 - 3
        assertEquals(250, ledgerRepository.getCurrentBalance("C2")); // unaffected
    }

    // ---- Concurrency Tests ----------------------------------------------------

    @Test
    @DisplayName("Concurrent purchases are applied without credit loss")
    void concurrency_concurrentPurchases_noCreditLoss() throws InterruptedException {
        int threadCount = 10;
        CountDownLatch latch = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    latch.await();
                    billingService.processPurchase(new PurchaseRecord("C_CONCURRENT", "BASIC", "2026-03-02T13:10:00Z"));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        latch.countDown(); // Release all threads simultaneously
        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);

        // 10 purchases of BASIC (100 credits each) = 1000 credits total
        assertEquals(threadCount * 100, ledgerRepository.getCurrentBalance("C_CONCURRENT"));
        assertEquals(threadCount, ledgerRepository.getEntriesForCustomer("C_CONCURRENT").size());
    }

    @Test
    @DisplayName("Concurrent usage respects balance — no overshooting below zero")
    void concurrency_concurrentUsage_balanceNeverNegative() throws InterruptedException {
        // Give C1 exactly 10 credits
        billingService.processPurchase(new PurchaseRecord("C1", "BASIC", "2026-03-02T13:10:00Z"));
        // Exhaust to 10 credits
        for (int i = 0; i < 90; i++) {
            billingService.processUsage(new UsageRecord("C1", "S1", "2026-03-02T13:10:00Z"));
        }
        assertEquals(10, ledgerRepository.getCurrentBalance("C1"));

        // Now 20 threads each try to use S1 (1 credit) simultaneously
        int threadCount = 20;
        CountDownLatch latch = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    latch.await();
                    billingService.processUsage(new UsageRecord("C1", "S1", "2026-03-02T13:10:00Z"));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        latch.countDown();
        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);

        // Balance must never go below 0
        int finalBalance = ledgerRepository.getCurrentBalance("C1");
        assertTrue(finalBalance >= 0, "Balance went negative: " + finalBalance);

        // Exactly 10 usages should have succeeded, 10 denied
        List<LedgerEntry> entries = ledgerRepository.getEntriesForCustomer("C1");
        long approved = entries.stream().filter(e -> e.getEntryType() == EntryType.SERVICE_USAGE).count();
        long denied   = entries.stream().filter(e -> e.getEntryType() == EntryType.SERVICE_DENIED).count();

        assertEquals(0, finalBalance);
        // 90 initial usages + 10 approved concurrent + 10 denied concurrent = 110 usage entries + 1 purchase
        assertEquals(10, approved - 90); // 10 of the concurrent approved
        assertEquals(10, denied);
    }

    // ---- Helpers ---------------------------------------------------------------

    private com.graviton.model.PricingInfo buildPricingInfo() {
        // Build via JSON-equivalent using direct instantiation
       
        // Use Jackson to build from a JSON string instead
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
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
            return mapper.readValue(json, com.graviton.model.PricingInfo.class);
        } catch (Exception e) {
            throw new RuntimeException("Failed to build test pricing info", e);
        }
    }
}
