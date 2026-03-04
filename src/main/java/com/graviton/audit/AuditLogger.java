package com.graviton.audit;

import com.graviton.model.LedgerEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Structured audit logger for all ledger events.
 *
 * Every billing operation (purchase, usage, denial) is logged in a
 * machine-parseable format suitable for ingestion by log aggregators
 *
 * Log format (pipe-delimited for easy parsing):
 * AUDIT | entryId | customerId | entryType | referenceId | delta | balanceBefore | balanceAfter | eventTimestamp
 */
public class AuditLogger {

    private static final Logger logger = LoggerFactory.getLogger("GRAVITON.AUDIT");

    private static final String FORMAT =
            "AUDIT | entryId={} | customer={} | type={} | ref={} | delta={} | before={} | after={} | eventTs={}";

    /**
     * Logs a ledger entry to the structured audit trail.
     * Thread-safe — SLF4J/Logback handles concurrent writes.
     */
    public void log(LedgerEntry entry) {
        logger.info(FORMAT,
                entry.getEntryId(),
                entry.getCustomerId(),
                entry.getEntryType(),
                entry.getReferenceId(),
                entry.getCreditsDelta(),
                entry.getBalanceBefore(),
                entry.getBalanceAfter(),
                entry.getEventTimestamp());
    }

    /**
     * Logs application startup metadata.
     */
    public void logStartup(String pricingFile, String purchaseFile, String usageFile, String outputFile) {
        logger.info("GRAVITON ENGINE STARTING | pricing={} | purchase={} | usage={} | output={}",
                pricingFile, purchaseFile, usageFile, outputFile);
    }

    /**
     * Logs application completion summary.
     */
    public void logCompletion(int totalEntries, String outputFile) {
        logger.info("GRAVITON ENGINE COMPLETE | totalEntries={} | outputFile={}", totalEntries, outputFile);
    }
}
