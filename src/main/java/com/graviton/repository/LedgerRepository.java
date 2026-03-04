package com.graviton.repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.graviton.model.LedgerEntry;

/**
 * Thread-safe, append-only in-memory ledger repository.
 *
 * Design principles:
 * - Entries are never modified or removed once written (ledger guarantee).
 * - CopyOnWriteArrayList ensures safe concurrent reads of the global log.
 * - ConcurrentHashMap ensures safe per-customer index without full table locks.
 * - Balance state is derived from ledger entries, not stored separately,
 *   ensuring the ledger is the single source of truth.
 */
public class LedgerRepository {

    // Global append-only log — ordered by insertion
    private final CopyOnWriteArrayList<LedgerEntry> globalLedger = new CopyOnWriteArrayList<>();

    // Per-customer index for O(1) customer lookup without scanning global log
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<LedgerEntry>> customerIndex = new ConcurrentHashMap<>();

    /**
     * Appends a new entry to the ledger. Thread-safe.
     * Once appended, an entry is immutable and permanent.
     */
    public void append(LedgerEntry entry) {
        globalLedger.add(entry);
        customerIndex
                .computeIfAbsent(entry.getCustomerId(), id -> new CopyOnWriteArrayList<>())
                .add(entry);
    }

    /**
     * Returns an unmodifiable snapshot of all entries for a given customer,
     * in the order they were recorded.
     */
    public List<LedgerEntry> getEntriesForCustomer(String customerId) {
        List<LedgerEntry> entries = customerIndex.get(customerId);
        return entries == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(entries));
    }

    /**
     * Returns all known customer IDs.
     */
    public List<String> getAllCustomerIds() {
        return List.copyOf(customerIndex.keySet());
    }

    /**
     * Returns an unmodifiable snapshot of the full global ledger.
     */
    public List<LedgerEntry> getAllEntries() {
        return Collections.unmodifiableList(new ArrayList<>(globalLedger));
    }

    /**
     * Returns the current balance for a customer by reading the last ledger entry.
     * Falls back to 0 if no entries exist (new customer).
     */
    public int getCurrentBalance(String customerId) {
        List<LedgerEntry> entries = customerIndex.get(customerId);
        if (entries == null || entries.isEmpty()) {
            return 0;
        }
        return entries.get(entries.size() - 1).getBalanceAfter();
    }

    /**
     * Returns total number of entries in the ledger. Useful for audit reporting.
     */
    public int totalEntryCount() {
        return globalLedger.size();
    }
}
