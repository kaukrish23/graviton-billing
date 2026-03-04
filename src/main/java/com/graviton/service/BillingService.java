package com.graviton.service;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

import com.graviton.audit.AuditLogger;
import com.graviton.model.LedgerEntry;
import com.graviton.model.LedgerEntry.EntryType;
import com.graviton.model.PurchaseRecord;
import com.graviton.model.UsageRecord;
import com.graviton.repository.LedgerRepository;

/**
 * Core billing service responsible for processing purchases and service usage.
 *
 * Concurrency model:
 * - Per-customer Re-entrantLocks prevent race conditions on individual account balances
 *   without blocking operations on unrelated customers.
 * - The LedgerRepository is independently thread-safe.
 * - Balance reads inside a lock ensure the check-then-act pattern is atomic.
 *
 * All state mutations produce ledger entries before returning — the ledger is always
 * consistent with the in-memory balance.
 */
public class BillingService {

    private final LedgerRepository ledgerRepository;
    private final PricingService pricingService;
    private final AuditLogger auditLogger;

    // Per-customer locks — striped locking for high concurrency
    private final ConcurrentHashMap<String, ReentrantLock> customerLocks = new ConcurrentHashMap<>();

    public BillingService(LedgerRepository ledgerRepository,
                          PricingService pricingService,
                          AuditLogger auditLogger) {
        this.ledgerRepository = ledgerRepository;
        this.pricingService   = pricingService;
        this.auditLogger      = auditLogger;
    }

    /**
     * Processes a credit package purchase for a customer.
     * Always succeeds — credits are added unconditionally.
     */
    public LedgerEntry processPurchase(PurchaseRecord record) {
        String customerId = record.getCustomerId();
        String packageId  = record.getPackageId();

        int creditsToAdd = pricingService.getCreditsForPackage(packageId);
        ReentrantLock lock = getLockForCustomer(customerId);
        lock.lock();
        try {
            int balanceBefore = ledgerRepository.getCurrentBalance(customerId);
            int balanceAfter  = balanceBefore + creditsToAdd;

            LedgerEntry entry = LedgerEntry.builder()
                    .entryId(generateEntryId())
                    .customerId(customerId)
                    .entryType(EntryType.CREDIT_PURCHASE)
                    .referenceId(packageId)
                    .creditsDelta(creditsToAdd)
                    .balanceBefore(balanceBefore)
                    .balanceAfter(balanceAfter)
                    .eventTimestamp(record.getTimestamp())
                    .description("Purchased package [" + packageId + "] → +" + creditsToAdd + " credits")
                    .build();

            ledgerRepository.append(entry);
            auditLogger.log(entry);
            return entry;

        } finally {
            lock.unlock();
        }
    }

    /**
     * Processes a service usage request for a customer.
     *
     * If the customer has insufficient credits, the usage is denied and
     * a SERVICE_DENIED ledger entry is written — the denial itself is auditable.
     */
    public LedgerEntry processUsage(UsageRecord record) {
        String customerId = record.getCustomerId();
        String serviceId  = record.getServiceId();

        int creditsRequired = pricingService.getCreditsForService(serviceId);
        ReentrantLock lock = getLockForCustomer(customerId);
        lock.lock();
        try {
            int balanceBefore = ledgerRepository.getCurrentBalance(customerId);

            if (balanceBefore < creditsRequired) {
                // Denied — insufficient credits
                LedgerEntry deniedEntry = LedgerEntry.builder()
                        .entryId(generateEntryId())
                        .customerId(customerId)
                        .entryType(EntryType.SERVICE_DENIED)
                        .referenceId(serviceId)
                        .creditsDelta(0)
                        .balanceBefore(balanceBefore)
                        .balanceAfter(balanceBefore)
                        .eventTimestamp(record.getTimestamp())
                        .description("DENIED usage of [" + serviceId + "] — required: "
                                + creditsRequired + ", available: " + balanceBefore)
                        .build();

                ledgerRepository.append(deniedEntry);
                auditLogger.log(deniedEntry);
                return deniedEntry;
            }

            // Approved
            int balanceAfter = balanceBefore - creditsRequired;

            LedgerEntry usageEntry = LedgerEntry.builder()
                    .entryId(generateEntryId())
                    .customerId(customerId)
                    .entryType(EntryType.SERVICE_USAGE)
                    .referenceId(serviceId)
                    .creditsDelta(-creditsRequired)
                    .balanceBefore(balanceBefore)
                    .balanceAfter(balanceAfter)
                    .eventTimestamp(record.getTimestamp())
                    .description("Used service [" + serviceId + "] → -" + creditsRequired + " credits")
                    .build();

            ledgerRepository.append(usageEntry);
            auditLogger.log(usageEntry);
            return usageEntry;

        } finally {
            lock.unlock();
        }
    }

    
    private ReentrantLock getLockForCustomer(String customerId) {
        return customerLocks.computeIfAbsent(customerId, id -> new ReentrantLock());
    }

    private String generateEntryId() {
        return UUID.randomUUID().toString();
    }
}
