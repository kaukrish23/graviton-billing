
# Graviton Billing Engine — Approach

  

This file talks about a brief write-up describing the approach, considerations and decisions made, and the reasoning behind them.

  

  

## Table of Contents

  

- [Where I Started](#where-i-started)

- [The Ledger as the Foundation](#the-ledger-as-the-foundation)

- [Handling Concurrency](#handling-concurrency)

- [Concurrency Behaviour](#concurrency-behaviour)

- [Per-Customer Locking](#per-customer-locking)

- [Thread-Safe Storage](#thread-safe-storage)

- [Ledger Atomicity](#ledger-atomicity)

- [Thread Safety Scope](#thread-safety-scope)

- [Ledger Guarantees](#ledger-guarantees)

- [Architecture](#architecture)

- [Component Summary](#component-summary)

- [Separation of Concerns](#separation-of-concerns)

- [Extensibility](#extensibility)

- [Design Decisions](#design-decisions)

  

  

---

  

  
  
  

  

## Where I Started

  

  

The first thing I did was resist the urge to jump straight into code. The problem looks simple on the surface — read some files, do some arithmetic, write an output — but the solution being for a billing system ,it is important to habdle scenarios around concurrency safety and audit readiness . So the first real decision was about data model, not code structure.

  

  

## The Ledger as the Foundation

  

  

The central idea here is that a **mutable balance counter is a liability**. If you store a customer's credit balance as a number you update in place, you lose history. You lose the ability to answer "how did we get here?" And in a billing context, that question will eventually get asked — by a customer disputing a charge, by an auditor, or by a developer chasing a bug at 2am.

  

  

So the design is built around an **append-only ledger** instead. Every event — whether a purchase, a successful usage, or a denied attempt — becomes a permanent record. Each record captures the balance before and after the event, which means the chain is self-verifying. You can reconstruct any customer's state at any point in time just by reading the ledger entries in order. The current balance is never stored separately; it's always derived from the last entry. 

  

  

## Handling Concurrency

  

  

Concurrency in billing is the place where things go quietly wrong. The classic failure mode is a race condition on the balance check: two threads both read a balance of 3, both decide there are enough credits for a 3-credit service, both deduct 3, and suddenly the balance is negative. No exception, no error — just wrong numbers.

  

  

The fix I went with is **per-customer locking**. Each customer gets their own `ReentrantLock`. When `BillingService` processes an event for a customer, it acquires that customer's lock, does the balance check and ledger write as a single atomic operation, then releases the lock. Two events for the same customer are serialized. Two events for *different* customers run in parallel with no contention at all.

  

  



  

  

## Concurrency Behaviour

  

  

The engine is designed to be safe under concurrent load from multiple threads processing different customers simultaneously.

  

  

## Per-Customer Locking

  

  

`BillingService` maintains a `ConcurrentHashMap<String, ReentrantLock>` where each customer ID maps to its own dedicated lock. This means:

  

  

- Operations for customer C1 and customer C2 run in parallel without contention.

  

- Operations for the same customer are serialised — the balance check and ledger write are atomic.

  

- The check-then-act pattern (read balance, compare, write entry) is fully enclosed within a single lock acquisition, preventing any race condition.

  

  

### Thread-Safe Storage

  

  

`LedgerRepository` uses:

  

-  `CopyOnWriteArrayList` for the global log — safe for concurrent reads without synchronisation overhead.

  

-  `ConcurrentHashMap` for the per-customer index — lock-free for distinct customers.

  

  

### Ledger Atomicity

  

  

The engine guarantees that:

  

- A balance can never go below zero due to concurrent denials.

  

- Every ledger entry's `balanceBefore` equals the `balanceAfter` of the immediately preceding entry for the same customer.

  

- No entry is ever modified after it is written.

  

  

### Thread Safety Scope

  

  

The current implementation is safe for concurrent usage across all service classes. If integrated into a web framework (e.g., Spring Boot), the same service beans can be declared as singletons with no additional configuration required.

  

  

---

  

  

## Ledger Guarantees

  

  

The ledger is the single source of truth. No mutable balance state exists outside of it.

  

  


  

Append-only - Entries are never modified or deleted once written

  

Self-verifying -  Each entry stores both `balanceBefore` and `balanceAfter` — the chain is independently verifiable

  

Denial audit -  Failed usage attempts are written as `SERVICE_DENIED` entries — denials are not silent

  

Balance derivation - Current balance is always read from the last entry's `balanceAfter`, not a separate counter |

  

Immutable records - `LedgerEntry` is a final class with no setters — it cannot be mutated post-construction 

  

No expiry - Credits do not expire. Package purchases accumulate indefinitely

  

  

To verify ledger integrity independently, check that for every customer: each entry's `balanceBefore` matches the previous entry's `balanceAfter`, and the final `balanceAfter` matches the reported closing balance.

  

---

## **Architecture**

  

See `docs/Graviton_Billing-Architecture.svg` for the full component diagram and `docs/Graviton_Billing-Logical-Flow.svg` for the end-to-end transaction flow.

  

  

## Component Summary

  

```

CLI (GravitonApp)

  

|

  

+-- InputParserService (JSON -> model objects, stateless)

  

+-- PricingService (catalog lookups, ConcurrentHashMap)

  

+-- BillingService (purchase + usage logic, per-customer locks)

  

| +-- LedgerRepository (append-only, thread-safe store)

  

| +-- AuditLogger (structured SLF4J event log)

  

+-- ReportService (reads ledger, writes output file)

  

```

  

---

## Separation of Concerns

  

  

The code is split along clear lines of responsibility:

  

  

-  **Parsing** is its own service. It deals only with JSON parsing and nothing else.

  

-  **Pricing** is its own service. It holds the catalog 

  

-  **Billing** is the core. It knows the rules — when to approve, when to deny, how to write a ledger entry.

  

-  **The repository** is purely storage. No decisions are made here.

  

-  **Reporting** only reads. It never touches any state that could be modified.

  

  

This separation matters practically: if you want to swap JSON for CSV input, you change only one class. If you want to change the report format, you change one class. Nothing is tangled together in a way that forces unrelated changes.

  

  

## Denied Transactions Are First-Class Events

  

  

One design choice worth calling out explicitly: 

  

  

## Audit Logging

  

  

Every ledger write also triggers a structured log entry via SLF4J. The format is pipe-delimited, which makes it easy to parse programmatically if you ever want to ship these logs to something like ELK or Splunk. The log captures the same before/after balance information as the ledger entry itself, so the audit trail exists independently of the output file.

  

  

## Extensibility

  

  

Because the ledger is the source of truth and nothing else holds derived state, a few things become straightforward extensions:

  

  

-  **Persistence**: swap the in-memory `CopyOnWriteArrayList` for a database table with an append-only insert policy, and the rest of the code doesn't change.

  

-  **REST API**: wrap `BillingService` in a Spring controller. The per-customer locking already handles concurrent HTTP requests correctly.

  

-  **Replay**: if you ever need to reconstruct state from scratch, you replay the input files. The ledger will reproduce identically.

  

  

The goal throughout was to build something that a developer could pick up, understand the intent of quickly, and extend with confidence — not something that needs a ten-minute explanation before you can touch it.

  

  

## Design Decisions

  

  

**Why an append-only ledger instead of a mutable balance counter?**

  

A mutable counter is a single point of failure — if it gets corrupted or desynchronised from real events, there is no way to reconstruct what happened. An append-only ledger stores every event with its pre- and post-state. The current balance is always derivable from the ledger, making the system self-verifying and audit-ready by default.

  

  

**Why per-customer locks instead of a global lock?**

  

A global lock would serialize all operations regardless of which customer they affect. Per-customer locks allow C1 and C2 to process concurrently while still guaranteeing that C1's own operations are strictly ordered. This scales linearly with the number of active customers.

  

  

**Why is `LedgerEntry` a final immutable class?**

  

Making `LedgerEntry` final and immutable ensures that nothing — including future developers, framework proxies, or serialisation libraries — can alter a recorded event after the fact.

  

  

**Why Jackson for JSON parsing and not a custom parser?**

  

Jackson is the de-facto standard in Java and its `ObjectMapper` is thread-safe after configuration. It also handles forward compatibility cleanly — extra fields in input files are ignored by default, making the engine resilient to schema evolution.

  

  

**Why SLF4J with Logback instead of java.util.logging?**

  

SLF4J provides a façade that decouples the application from any specific logging implementation. Logback gives rolling file appenders, configurable retention, and a pattern format that log aggregators understand out of the box. It is the most common production choice for JVM applications.

  
**Why denied transcations are treated as normal events?**

A denied usage attempt is not just a console warning or a returned error code. It gets written to the ledger as a `SERVICE_DENIED` entry, with the same structure as any other event — the required credits, the available balance, a timestamp, a unique ID. This means denials show up in the transaction history and in the audit log exactly like approved transactions do. You can query for them, report on them, and investigate them. A silent denial would have been easier to implement but its important to audit every event.
  

---