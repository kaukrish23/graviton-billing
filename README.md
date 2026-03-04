# Graviton Billing Engine

  

A command-line billing engine for the Graviton SaaS platform. Processes credit purchases and service usage events against a configurable pricing catalog, producing a full immutable transaction history per customer.

  

---

  

## Table of Contents

  

- [Overview](#overview)

- [Project Structure](#project-structure)

- [Requirements](#requirements)

- [Build](#build)

- [Run](#run)

- [Input Formats](#input-formats)

- [Output Format](#output-format)

- [Running Tests](#running-tests)

- [Audit Trail](#audit-trail)

  
  

---

  

## Overview

  

Graviton offers 3 services (S1, S2, S3) consumed through a credit-based model. Customers purchase credit packages (Basic, Standard, Premium) and spend those credits by using services. This engine:

  

- Accepts three JSON input files (pricing, purchases, usage)

- Processes all events through an append-only ledger

- Produces a detailed, human-readable transaction history

- Denies and records any usage attempt that exceeds a customer's available balance

- Logs every event to a structured audit file

  

---

  

## Project Structure

  

```

graviton-billing/

├── pom.xml

├── README.md

├── docs/

│ ├── Graviton_Billing-Architecture.svg # System component diagram

│ └── Graviton_Billing-Logical-Flow.svg # Transaction flow diagram

├── input/

│ ├── pricing.json # Pricing catalog

│ ├── purchases.json #  Purchase events

│ └── usage.json # Usage events

├── output/

│ └── transaction_history.txt # Generated on each run

├── logs/

│ └── graviton-audit.log # Rolling structured audit log

└── src/

├── main/java/com/graviton/

│ ├── cli/

│ │ └── GravitonApp.java # Entry point

│ ├── model/

│ │ ├── LedgerEntry.java # Immutable ledger record

│ │ ├── Service.java

│ │ ├── CreditPackage.java

│ │ ├── PurchaseRecord.java

│ │ ├── UsageRecord.java

│ │ └── PricingInfo.java

│ ├── service/

│ │ ├── BillingService.java # Core business logic

│ │ ├── PricingService.java # Catalog lookups

│ │ ├── InputParserService.java # JSON parsing

│ │ └── ReportService.java # Output generation

│ ├── repository/

│ │ └── LedgerRepository.java # Thread-safe ledger store

│ └── audit/

│ └── AuditLogger.java # Structured logging

└── test/java/com/graviton/service/

├── BillingServiceTest.java

├── PricingServiceTest.java

└── LedgerRepositoryTest.java

```

  

---

  

## Requirements

  

| Requirement | Version |Comments|


| Java | 17 or higher |

| Maven | 3.6 or higher |Added dependencies to cover areas like Junits|

| OS | Any (Linux, macOS, Windows) |

  

---

  

## Build

  

```bash

  

# Build the JAR (includes all dependencies)

mvn  clean  package

  

# The executable JAR is produced at:

# target/graviton-billing-1.0.0.jar

```

  

To skip tests during build:

  

```bash

mvn  clean  package

## To skip tests , use the bekow option

mvn  clean  package  -DskipTests

```

  

---

  

## Run

  

```bash

java  -jar  target/graviton-billing-1.0.0.jar  \

input/pricing.json \

input/purchases.json  \

input/usage.json \

output/transaction_history.txt

```

  

### Arguments

  

| Position | Argument | Description |


| 1 | `pricing.json` | Service and credit package definitions |

| 2 | `purchases.json` | Customer package purchase events |

| 3 | `usage.json` | Customer service usage events |

| 4 | `output.txt` | Path where the transaction history is written |

  

Note : All four arguments are required. The output directory must exist before running.

  

### Exit Codes

  

| Code | Meaning |


| 0 | Success |

| 1 | Invalid arguments or unknown service/package reference |

| 2 | IO or processing error |

  

---

  

## Input Formats

  

All input files are UTF-8 encoded JSON.

  

### pricing.json

  

Defines the available services and credit packages. This file is loaded once at startup and its contents are treated as the authoritative catalog.

  

```json

{

"services": [

{ "serviceId": "S1", "creditsPerUsage": 1 },

{ "serviceId": "S2", "creditsPerUsage": 2 },

{ "serviceId": "S3", "creditsPerUsage": 3 }

],

"packages": [

{ "packageId": "BASIC", "credits": 100, "priceUsd": 100.00 },

{ "packageId": "STANDARD", "credits": 250, "priceUsd": 225.00 },

{ "packageId": "PREMIUM", "credits": 500, "priceUsd": 450.00 }

]

}

```

  

| Field | Type | Description |


| `serviceId` | String | Unique service identifier |

| `creditsPerUsage` | int | Credits consumed per single usage |

| `packageId` | String | Unique package identifier |

| `credits` | int | Credits granted on purchase |

| `priceUsd` | double | Package price in USD  |

  

### purchases.json

  

A JSON array of purchase events. Customers may appear multiple times — each purchase adds credits independently.

  

```json

[

{ "customerId": "C1", "packageId": "BASIC", "timestamp": "2026-03-02T12:53:00.000Z" },

{ "customerId": "C1", "packageId": "STANDARD", "timestamp": "2026-03-02T12:53:00.000Z" },

{ "customerId": "C2", "packageId": "PREMIUM", "timestamp": "2026-03-02T12:53:00.000Z" }

]

```

  

| Field | Type | Description |


| `customerId` | String | Customer identifier |

| `packageId` | String | Must match a packageId in pricing.json |

| `timestamp` | String | ISO-8601 event timestamp (preserved in ledger) |

  

### usage.json

  

A JSON array of service usage events. Events are processed in the order they appear.

  

```json

[

{ "customerId": "C1", "serviceId": "S1", "timestamp": "2026-03-02T12:53:00.000Z" },

{ "customerId": "C1", "serviceId": "S2", "timestamp": "2026-03-02T12:53:00.000Z" },

{ "customerId": "C2", "serviceId": "S3", "timestamp": "2026-03-02T12:53:00.000Z" }

]

```

  

| Field | Type | Description |


| `customerId` | String | Customer identifier |

| `serviceId` | String | Must match a serviceId in pricing.json |

| `timestamp` | String | Event timestamp (preserved in ledger) |

  

**Note:** If a customer references a `serviceId` or `packageId` not found in the pricing catalog, the engine throws `IllegalArgumentException` and exits with code 1.

  

---

  

## Output Format

  

The output file contains one section per customer, sorted alphabetically by customer ID. Each section shows every ledger entry (purchase, usage, or denial) with full balance chain visibility. Example below

  

```

================================================================================

GRAVITON BILLING ENGINE - SAMPLE TRANSACTION HISTORY REPORT

Generated : 2026-03-02T12:53:00.000Z

Total Entries : 21

================================================================================

  

--------------------------------------------------------------------------------

Customer : C1 | Final Balance : 336 credits

--------------------------------------------------------------------------------

Entry ID Type Reference Delta Before After

------------------------------------ ------------------ -------- -------- -------- --------

5581d460-c3d1-4e76-9f1a-b45854b35840 CREDIT_PURCHASE BASIC +100 0 100

Event: 2026-03-02T12:53:00.000Z Recorded: 2026-03-02T12:53:00.000Z

Note : Purchased package [BASIC] -> +100 credits

  

...

  

11 transaction(s) | Closing balance: 336 credits

```

  

Denied usage entries appear with type `SERVICE_DENIED`, a delta of 0, and an explanation noting the required vs available credits.

  

---

  

## Running Tests

  

```bash

# Run all tests

mvn  test

  

# Run a specific test class

mvn  test  -Dtest=BillingServiceTest

  

# Run with verbose output

mvn  test  -Dsurefire.useFile=false

```

  

### Test Coverage

  

| Test Class | What it covers |

|---|---|

| `BillingServiceTest` | Purchase credit, usage deduction, denial, concurrency safety, ledger chain integrity |

| `PricingServiceTest` | Service/package lookup, unknown ID handling, load counts |

| `LedgerRepositoryTest` | Append, balance derivation, customer isolation, immutability |

  

The concurrency tests use `CountDownLatch` to release multiple threads simultaneously, verifying that balances remain consistent under high parallelism.

  

---

  

## Audit Trail

  

Every billing event is logged to `logs/graviton-audit.log` in a pipe-delimited format suitable for ingestion by ELK, Splunk, CloudWatch, or any log aggregator.
Example below.
  

```

2026-03-02T12:53:00.000Z | AUDIT | entryId=5581d460-... | customer=C1 | type=CREDIT_PURCHASE | ref=BASIC | delta=100 | before=0 | after=100 | eventTs=2026-03-02T12:53:00.000Z

2026-03-02T12:53:00.000Z | AUDIT | entryId=f7eb02de-... | customer=C1 | type=SERVICE_USAGE | ref=S1 | delta=-1 | before=100 | after=99 | eventTs=2026-03-02T12:53:00.000Z

2026-03-02T12:53:00.000Z | AUDIT | entryId=d1562a8b-... | customer=C4 | type=SERVICE_DENIED | ref=S1 | delta=0 | before=0 | after=0 | eventTs=2026-03-02T12:53:00.000Z

```

  

Logs roll daily and are retained for 90 days by default (configurable in `src/main/resources/logback.xml`).

  

---