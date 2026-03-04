package com.graviton.model;

import java.time.Instant;

/**
 * Immutable ledger entry representing a single financial event in a customer's account.
 *
 * Each entry captures the state before and after the event — making the ledger
 * self-verifiable and audit-ready without relying on derived state.
 *
 * Entries are append-only. Once written, they are never modified or deleted.
 */
public final class LedgerEntry {

    public enum EntryType {
        CREDIT_PURCHASE,
        SERVICE_USAGE,
        SERVICE_DENIED
    }

    private final String entryId;
    private final String customerId;
    private final EntryType entryType;
    private final String referenceId;       // packageId or serviceId
    private final int creditsDelta;         // positive = credit added, negative = deducted
    private final int balanceBefore;
    private final int balanceAfter;
    private final String eventTimestamp;    // from input file
    private final String recordedAt;        // clock time of ledger write
    private final String description;

    private LedgerEntry(Builder builder) {
        this.entryId       = builder.entryId;
        this.customerId    = builder.customerId;
        this.entryType     = builder.entryType;
        this.referenceId   = builder.referenceId;
        this.creditsDelta  = builder.creditsDelta;
        this.balanceBefore = builder.balanceBefore;
        this.balanceAfter  = builder.balanceAfter;
        this.eventTimestamp = builder.eventTimestamp;
        this.recordedAt    = builder.recordedAt;
        this.description   = builder.description;
    }

 
    public String getEntryId()        { return entryId; }
    public String getCustomerId()     { return customerId; }
    public EntryType getEntryType()   { return entryType; }
    public String getReferenceId()    { return referenceId; }
    public int getCreditsDelta()      { return creditsDelta; }
    public int getBalanceBefore()     { return balanceBefore; }
    public int getBalanceAfter()      { return balanceAfter; }
    public String getEventTimestamp() { return eventTimestamp; }
    public String getRecordedAt()     { return recordedAt; }
    public String getDescription()    { return description; }

    
    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String entryId;
        private String customerId;
        private EntryType entryType;
        private String referenceId;
        private int creditsDelta;
        private int balanceBefore;
        private int balanceAfter;
        private String eventTimestamp;
        private String recordedAt = Instant.now().toString();
        private String description;

        public Builder entryId(String entryId)               { this.entryId = entryId; return this; }
        public Builder customerId(String customerId)         { this.customerId = customerId; return this; }
        public Builder entryType(EntryType entryType)        { this.entryType = entryType; return this; }
        public Builder referenceId(String referenceId)       { this.referenceId = referenceId; return this; }
        public Builder creditsDelta(int creditsDelta)        { this.creditsDelta = creditsDelta; return this; }
        public Builder balanceBefore(int balanceBefore)      { this.balanceBefore = balanceBefore; return this; }
        public Builder balanceAfter(int balanceAfter)        { this.balanceAfter = balanceAfter; return this; }
        public Builder eventTimestamp(String eventTimestamp) { this.eventTimestamp = eventTimestamp; return this; }
        public Builder recordedAt(String recordedAt)         { this.recordedAt = recordedAt; return this; }
        public Builder description(String description)       { this.description = description; return this; }

        public LedgerEntry build() {
            if (entryId == null || customerId == null || entryType == null) {
                throw new IllegalStateException("entryId, customerId, and entryType are required");
            }
            return new LedgerEntry(this);
        }
    }

    @Override
    public String toString() {
        return String.format("[%s] %s | Customer: %s | Ref: %s | Delta: %+d | Before: %d | After: %d | %s",
                recordedAt, entryType, customerId, referenceId, creditsDelta,
                balanceBefore, balanceAfter, description);
    }
}
