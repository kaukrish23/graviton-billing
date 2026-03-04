package com.graviton.service;

import com.graviton.model.LedgerEntry;
import com.graviton.model.LedgerEntry.EntryType;
import com.graviton.repository.LedgerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("LedgerRepository Tests")
class LedgerRepositoryTest {

    private LedgerRepository repo;

    @BeforeEach
    void setUp() {
        repo = new LedgerRepository();
    }

    @Test
    @DisplayName("New customer has zero balance")
    void getCurrentBalance_newCustomer_returnsZero() {
        assertEquals(0, repo.getCurrentBalance("NEW_CUSTOMER"));
    }

    @Test
    @DisplayName("Appended entry is retrievable for customer")
    void append_entryIsRetrievableForCustomer() {
        LedgerEntry entry = buildEntry("C1", EntryType.CREDIT_PURCHASE, 100, 0, 100);
        repo.append(entry);

        List<LedgerEntry> entries = repo.getEntriesForCustomer("C1");
        assertEquals(1, entries.size());
        assertEquals(entry.getEntryId(), entries.get(0).getEntryId());
    }

    @Test
    @DisplayName("Balance is derived from last ledger entry's balanceAfter")
    void getCurrentBalance_returnsLastEntryBalanceAfter() {
        repo.append(buildEntry("C1", EntryType.CREDIT_PURCHASE, 100, 0, 100));
        repo.append(buildEntry("C1", EntryType.SERVICE_USAGE,   -1, 100, 99));

        assertEquals(99, repo.getCurrentBalance("C1"));
    }

    @Test
    @DisplayName("Entries for different customers are isolated")
    void getEntriesForCustomer_isolatesCustomers() {
        repo.append(buildEntry("C1", EntryType.CREDIT_PURCHASE, 100, 0, 100));
        repo.append(buildEntry("C2", EntryType.CREDIT_PURCHASE, 250, 0, 250));

        assertEquals(1, repo.getEntriesForCustomer("C1").size());
        assertEquals(1, repo.getEntriesForCustomer("C2").size());
        assertEquals(100, repo.getCurrentBalance("C1"));
        assertEquals(250, repo.getCurrentBalance("C2"));
    }

    @Test
    @DisplayName("getAllEntries returns all entries across all customers")
    void getAllEntries_returnsAllEntries() {
        repo.append(buildEntry("C1", EntryType.CREDIT_PURCHASE, 100, 0, 100));
        repo.append(buildEntry("C2", EntryType.CREDIT_PURCHASE, 250, 0, 250));
        repo.append(buildEntry("C1", EntryType.SERVICE_USAGE,  -1, 100, 99));

        assertEquals(3, repo.getAllEntries().size());
    }

    @Test
    @DisplayName("getEntriesForCustomer returns unmodifiable list")
    void getEntriesForCustomer_returnsUnmodifiableList() {
        repo.append(buildEntry("C1", EntryType.CREDIT_PURCHASE, 100, 0, 100));

        List<LedgerEntry> entries = repo.getEntriesForCustomer("C1");
        assertThrows(UnsupportedOperationException.class, () -> entries.add(buildEntry("C1", EntryType.SERVICE_USAGE, -1, 100, 99)));
    }

    @Test
    @DisplayName("totalEntryCount reflects all appended entries")
    void totalEntryCount_isAccurate() {
        assertEquals(0, repo.totalEntryCount());
        repo.append(buildEntry("C1", EntryType.CREDIT_PURCHASE, 100, 0, 100));
        repo.append(buildEntry("C1", EntryType.SERVICE_USAGE,   -1, 100, 99));
        assertEquals(2, repo.totalEntryCount());
    }

    @Test
    @DisplayName("getAllCustomerIds returns all distinct customers")
    void getAllCustomerIds_returnsAllCustomers() {
        repo.append(buildEntry("C1", EntryType.CREDIT_PURCHASE, 100, 0, 100));
        repo.append(buildEntry("C2", EntryType.CREDIT_PURCHASE, 250, 0, 250));
        repo.append(buildEntry("C1", EntryType.SERVICE_USAGE,  -1, 100, 99));

        List<String> ids = repo.getAllCustomerIds();
        assertEquals(2, ids.size());
        assertTrue(ids.contains("C1"));
        assertTrue(ids.contains("C2"));
    }

    // ---- Helper ---------------------------------------------------------------

    private LedgerEntry buildEntry(String customerId, EntryType type, int delta, int before, int after) {
        return LedgerEntry.builder()
                .entryId(java.util.UUID.randomUUID().toString())
                .customerId(customerId)
                .entryType(type)
                .referenceId("REF")
                .creditsDelta(delta)
                .balanceBefore(before)
                .balanceAfter(after)
                .eventTimestamp("2026-03-02T13:10:00Z")
                .description("Test entry")
                .build();
    }
}
