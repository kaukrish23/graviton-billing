package com.graviton.cli;

import com.graviton.audit.AuditLogger;
import com.graviton.model.PricingInfo;
import com.graviton.model.PurchaseRecord;
import com.graviton.model.UsageRecord;
import com.graviton.repository.LedgerRepository;
import com.graviton.service.*;

import java.util.List;

/**
 * Graviton Billing Engine — Command Line Entry Point.
 *
 * Usage:
 *   java -jar graviton-billing-1.0.0.jar <pricing.json> <purchases.json> <usage.json> <output.txt>
 *
 * Arguments (positional, all required):
 *   1. pricing.json   — Service and package definitions
 *   2. purchases.json — Customer purchase events
 *   3. usage.json     — Customer service usage events
 *   4. output.txt     — Path for the transaction history output file
 *
 * Exit codes:
 *   0 — Success
 *   1 — Invalid arguments or file not found
 *   2 — Processing error
 */
public class GravitonApp {

    private static final int EXIT_BAD_ARGS      = 1;
    private static final int EXIT_PROCESS_ERROR = 2;

    public static void main(String[] args) {
        if (args.length != 4) {
            System.err.println("ERROR: Expected 4 arguments.");
            System.err.println("Usage: graviton-billing.jar <pricing.json> <purchases.json> <usage.json> <output.txt>");
            System.exit(EXIT_BAD_ARGS);
        }

        String pricingFile  = args[0];
        String purchaseFile = args[1];
        String usageFile    = args[2];
        String outputFile   = args[3];

        // Wire up the application
        AuditLogger      auditLogger      = new AuditLogger();
        LedgerRepository ledgerRepository = new LedgerRepository();
        PricingService   pricingService   = new PricingService();
        BillingService   billingService   = new BillingService(ledgerRepository, pricingService, auditLogger);
        InputParserService parserService  = new InputParserService();
        ReportService    reportService    = new ReportService(ledgerRepository);

        auditLogger.logStartup(pricingFile, purchaseFile, usageFile, outputFile);

        try {
            // Step 1: Load pricing catalog
            System.out.println("[1/4] Loading pricing information from: " + pricingFile);
            PricingInfo pricingInfo = parserService.parsePricingFile(pricingFile);
            pricingService.load(pricingInfo);
            System.out.println("      Loaded " + pricingService.serviceCount() + " service(s), "
                    + pricingService.packageCount() + " package(s).");

            // Step 2: Process purchases
            System.out.println("[2/4] Processing purchases from: " + purchaseFile);
            List<PurchaseRecord> purchases = parserService.parsePurchaseFile(purchaseFile);
            for (PurchaseRecord purchase : purchases) {
                billingService.processPurchase(purchase);
            }
            System.out.println("      Processed " + purchases.size() + " purchase(s).");

            // Step 3: Process usage
            System.out.println("[3/4] Processing usage events from: " + usageFile);
            List<UsageRecord> usageRecords = parserService.parseUsageFile(usageFile);
            long denied = 0;
            for (UsageRecord usage : usageRecords) {
                var entry = billingService.processUsage(usage);
                if (entry.getEntryType() == com.graviton.model.LedgerEntry.EntryType.SERVICE_DENIED) {
                    denied++;
                    System.out.println("      [DENIED] Customer " + usage.getCustomerId()
                            + " attempted to use " + usage.getServiceId() + " — insufficient credits.");
                }
            }
            System.out.println("      Processed " + usageRecords.size() + " usage event(s). ("
                    + denied + " denied)");

            // Step 4: Write report
            System.out.println("[4/4] Writing transaction history to: " + outputFile);
            reportService.writeReport(outputFile);
            System.out.println("      Report written successfully.");

            auditLogger.logCompletion(ledgerRepository.totalEntryCount(), outputFile);
            System.out.println("\nDone. Total ledger entries: " + ledgerRepository.totalEntryCount());

        } catch (IllegalArgumentException e) {
            System.err.println("CONFIGURATION ERROR: " + e.getMessage());
            System.exit(EXIT_BAD_ARGS);
        } catch (Exception e) {
            System.err.println("PROCESSING ERROR: " + e.getMessage());
            e.printStackTrace();
            System.exit(EXIT_PROCESS_ERROR);
        }
    }
}
