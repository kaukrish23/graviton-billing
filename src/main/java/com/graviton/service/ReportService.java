package com.graviton.service;

import com.graviton.model.LedgerEntry;
import com.graviton.repository.LedgerRepository;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.time.Instant;
import java.util.List;

/**
 * Generates the human-readable transaction history output file from ledger entries.
 *
 * The report is produced by reading the ledger — not from any mutable state —
 * which guarantees the output reflects exactly what was recorded.
 */
public class ReportService {

    private final LedgerRepository ledgerRepository;

    public ReportService(LedgerRepository ledgerRepository) {
        this.ledgerRepository = ledgerRepository;
    }

    /**
     * Writes the full transaction history to the specified output file path.
     * Customers are reported in the order they first appear in the ledger.
     */
    public void writeReport(String outputPath) throws IOException {
        List<String> customerIds = ledgerRepository.getAllCustomerIds()
                .stream()
                .sorted()
                .toList();

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(outputPath))) {
            writeHeader(writer);

            for (String customerId : customerIds) {
                writeCustomerSection(writer, customerId);
            }

            writeFooter(writer);
        }
    }

    // ---- Private helpers -------------------------------------------------------

    private void writeHeader(BufferedWriter writer) throws IOException {
        writer.write("================================================================================");
        writer.newLine();
        writer.write("  GRAVITON BILLING ENGINE — TRANSACTION HISTORY REPORT");
        writer.newLine();
        writer.write("  Generated : " + Instant.now());
        writer.newLine();
        writer.write("  Total Entries : " + ledgerRepository.totalEntryCount());
        writer.newLine();
        writer.write("================================================================================");
        writer.newLine();
        writer.newLine();
    }

    private void writeCustomerSection(BufferedWriter writer, String customerId) throws IOException {
        List<LedgerEntry> entries = ledgerRepository.getEntriesForCustomer(customerId);
        int finalBalance = ledgerRepository.getCurrentBalance(customerId);

        writer.write("--------------------------------------------------------------------------------");
        writer.newLine();
        writer.write(String.format("  Customer : %-20s  |  Final Balance : %d credits", customerId, finalBalance));
        writer.newLine();
        writer.write("--------------------------------------------------------------------------------");
        writer.newLine();
        writer.write(String.format("  %-36s  %-18s  %-16s  %8s  %8s  %8s",
                "Entry ID", "Type", "Reference", "Delta", "Before", "After"));
        writer.newLine();
        writer.write(String.format("  %-36s  %-18s  %-16s  %8s  %8s  %8s",
                repeat("-", 36), repeat("-", 18), repeat("-", 16),
                repeat("-", 8), repeat("-", 8), repeat("-", 8)));
        writer.newLine();

        for (LedgerEntry entry : entries) {
            writer.write(String.format("  %-36s  %-18s  %-16s  %+8d  %8d  %8d",
                    entry.getEntryId(),
                    entry.getEntryType(),
                    entry.getReferenceId(),
                    entry.getCreditsDelta(),
                    entry.getBalanceBefore(),
                    entry.getBalanceAfter()));
            writer.newLine();
            writer.write(String.format("    Event: %-30s  Recorded: %s",
                    entry.getEventTimestamp(), entry.getRecordedAt()));
            writer.newLine();
            writer.write("    Note  : " + entry.getDescription());
            writer.newLine();
            writer.newLine();
        }

        writer.write(String.format("  %d transaction(s) | Closing balance: %d credits",
                entries.size(), finalBalance));
        writer.newLine();
        writer.newLine();
    }

    private void writeFooter(BufferedWriter writer) throws IOException {
        writer.write("================================================================================");
        writer.newLine();
        writer.write("  END OF REPORT");
        writer.newLine();
        writer.write("================================================================================");
        writer.newLine();
    }

    private String repeat(String s, int count) {
        return s.repeat(count);
    }
}
