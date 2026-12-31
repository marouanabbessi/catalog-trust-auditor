<p align="center">
  <img src="docs/hero.png" alt="Catalog Trust Auditor — deterministic catalog validation" width="100%">
</p>

<h1 align="center">Catalog Trust Auditor</h1>

<p align="center">
  <strong>Deterministic catalog validation for commerce, PIM and agent-ready feeds.</strong><br>
  Check the catalog before it ships — and get a rule and a reason when it fails.
</p>

<p align="center">
  <img alt="Kotlin 2.1" src="https://img.shields.io/badge/Kotlin-2.1-7F52FF?logo=kotlin&logoColor=white">
  <img alt="JVM 21" src="https://img.shields.io/badge/JVM-21-ED8B00?logo=openjdk&logoColor=white">
  <img alt="Gradle" src="https://img.shields.io/badge/Gradle-9.9-02303A?logo=gradle&logoColor=white">
  <img alt="CI" src="https://github.com/marouanabbessi/catalog-trust-auditor/actions/workflows/ci.yml/badge.svg">
  <img alt="Gates" src="https://img.shields.io/badge/gates-4-4B5563">
  <img alt="Architecture" src="https://img.shields.io/badge/architecture-DDD%20%2F%20hexagonal-4B5563">
  <img alt="Status" src="https://img.shields.io/badge/status-prototype-f59e0b">
</p>

---

## Why this exists

Feeds validate on **submit**. By then a bad barcode, an unsupported attribute, an unproven fitment
claim or a field with no source can already be live, disapproved, or invisible to the channels and
AI agents that read the catalog.

Catalog Trust Auditor is a deterministic, offline CLI that checks a product catalog
**before** it ships. It runs four gates:

- **Identity** — GTIN-8/12/13/14 length and GS1 mod-10 check digit, reserved and coupon ranges,
  per-channel rules.
- **Attributes** — an enrichment evidence contract: unsupported, conflicting, stale and
  unit-mismatched proposals are rejected, and every accepted field carries its evidence chain.
- **Relationships** — a fitment graph with year/make/model/engine/position dimensions and edge
  provenance; a claim is FITS only with a covering edge, otherwise UNKNOWN with the missing
  dimension.
- **Channels** — a feed builder with per-field provenance; unbacked fields are dropped and the
  output is validated against a per-channel schema.

> **The catalog is the interface.** If the identity, evidence, fitment or feed data is wrong, no
> amount of clever UI saves the sale. This tool catches it before submission and says exactly why.

## Requirements

- JDK 21
- `make` (or use `./gradlew` directly)
- Network access on the first build so Gradle can download the wrapper and dependencies

## Quick start

```bash
make test
make run ARGS="--catalog samples/catalog.csv --channels samples/channels.json --enrichment samples/enrichment.json --fitment samples/fitment.json --feed samples/feed.json --feed-schema samples/feed-schema.json --out out --format all"
```

The enrichment, fitment, feed and feed-schema inputs are optional. A gate passes when its input is
absent unless the channel explicitly requires the data (for example `requiredAttributes` or
`requireFitment`). When neither `--feed` nor `--feed-schema` is supplied, the feed section is
omitted from the CLI output and reports.

Or build a runnable distribution:

```bash
make build
build/install/catalog-trust-auditor/bin/catalog-trust-auditor \
  --catalog samples/catalog.csv \
  --channels samples/channels.json \
  --enrichment samples/enrichment.json \
  --fitment samples/fitment.json \
  --feed samples/feed.json \
  --feed-schema samples/feed-schema.json \
  --out out \
  --format all
```

Sample output:

```text
Catalog: samples/catalog.csv
Products: 9
Channels: 3
Results: 27 (GO 9, NO-GO 18)
Scorecard:
  google-merchant: 3/9 (33.3%)
  internal-pim: 5/9 (55.6%)
  marketplace: 1/9 (11.1%)
Evidence: 4 accepted, 5 rejected
Feed: 21 valid, 6 invalid
Wrote: out/report.json, out/report.csv, out/report.html, out/feed.json
```

The command exits **1** because the sample catalog contains NO-GO results. That is the point:
the gate fails loudly before the catalog reaches a channel.

## MCP server

The same rules are exposed as read-only Model Context Protocol tools over stdio, so an AI agent
can ask the catalog questions and get the rule and the reason back. Start the server with `--mcp`
and the same input files:

```bash
build/install/catalog-trust-auditor/bin/catalog-trust-auditor \
  --mcp \
  --catalog samples/catalog.csv \
  --channels samples/channels.json \
  --enrichment samples/enrichment.json \
  --fitment samples/fitment.json \
  --feed samples/feed.json \
  --feed-schema samples/feed-schema.json
```

Point an MCP client at that command, for example in `claude_desktop_config.json`:

```json
{
  "mcpServers": {
    "catalog-trust-auditor": {
      "command": "/absolute/path/to/build/install/catalog-trust-auditor/bin/catalog-trust-auditor",
      "args": [
        "--mcp",
        "--catalog", "/absolute/path/to/samples/catalog.csv",
        "--channels", "/absolute/path/to/samples/channels.json",
        "--enrichment", "/absolute/path/to/samples/enrichment.json",
        "--fitment", "/absolute/path/to/samples/fitment.json",
        "--feed", "/absolute/path/to/samples/feed.json",
        "--feed-schema", "/absolute/path/to/samples/feed-schema.json"
      ]
    }
  }
}
```

| Tool | Arguments | What it returns |
|---|---|---|
| `search_products` | `query?`, `category?`, `limit?` | Matching products with a per-channel GO/NO-GO summary |
| `get_product` | `id` | Product, channel results and gate checks, evidence, fitment edges and claims, built feed |
| `validate_gtin` | `gtin`, `channelId?` | Format, check digit, reserved/coupon flags; with `channelId`, the identity gate verdict |
| `check_channel_readiness` | `productId`, `channelId?` | GO/NO-GO per channel (or one channel) with the failing rule, message and checks |
| `explain_attribute` | `productId`, `attribute?` | Accepted and rejected evidence entries with rule, source, observed date and reason |
| `find_fitment` | `productId`, `year?`, `make?`, `model?`, `engine?`, `position?` | FITS with the covering edge and source, or UNKNOWN with the missing dimension |
| `audit_catalog` | — | Product/channel counts, GO/NO-GO totals, scorecard, evidence and feed summary |

Example: *"Can I list BP-43 on Google Merchant Center?"* → the agent calls
`check_channel_readiness` and gets `NO-GO`, rule `GTIN_CHECK_DIGIT`. *"What is the material of
BP-46?"* → `explain_attribute` returns two conflicting proposals rejected with `R2`. *"Does BP-42
fit a 2015 Volkswagen Golf VII 2.0 TDI front?"* → `find_fitment` returns `FITS` with the
manufacturer sheet as the source.

The server is read-only: every tool returns data from the catalog and the four gates, and missing
evidence comes back as a rule and a reason, never as a guess. It speaks JSON-RPC 2.0 over stdio
(newline-delimited JSON) and implements `initialize`, `ping`, `tools/list` and `tools/call`.

## How it works

```mermaid
flowchart LR
  A[catalog.csv / JSON / JSONL] --> B[CatalogReader]
  C[channels.json] --> D[ChannelRulesReader]
  E[enrichment.json] --> F[EnrichmentReader]
  G[fitment.json] --> H[FitmentReader]
  I[feed.json] --> J[FeedReader]
  K[feed-schema.json] --> L[FeedSchemaReader]
  B --> M[AuditCatalogUseCase]
  D --> M
  F --> M
  H --> M
  J --> M
  L --> M
  M --> N[AuditCatalog]
  N --> O[Identity gate]
  N --> P[Attributes gate]
  N --> Q[Relationships gate]
  N --> R[Channels gate]
  O --> S[GateResult + scorecard]
  P --> S
  Q --> S
  R --> S
  S --> T[ReportWriter: JSON / CSV / HTML]
  S --> U[FeedWriter: feed.json]
  S --> V[CLI exit code 0 / 1 / 2]
```

1. **Read** the catalog, channel rules and optional enrichment, fitment, feed and feed-schema
   inputs through ports.
2. **Audit** every product against every channel through the four gates.
3. **Combine** the checks into a GO/NO-GO verdict; the first failing rule is the headline.
4. **Report** the verdicts, scorecard, evidence chain and feed as JSON, CSV, HTML and `feed.json`.
5. **Exit** `0` when everything passes, `1` when any product × channel is NO-GO, `2` on invalid
   input.

## Architecture

The project follows a **DDD / hexagonal** structure. The domain is pure Kotlin; the application
layer depends on ports; the adapters are replaceable.

```text
catalog-trust-auditor/
├── src/main/kotlin/auditor/
│   ├── domain/
│   │   ├── model/              # Product, ChannelRule, Verdict, GateCheck, GateResult, ChannelScorecard, AuditReport, AuditContext
│   │   ├── gate/               # Gate port
│   │   ├── gtin/               # Gtin, GtinCheck, GtinGate
│   │   ├── enrichment/         # EnrichmentProposal, AttributeRule, EnrichmentEvaluator, EnrichmentGate, EvidenceEntry
│   │   ├── fitment/            # FitmentEdge, FitmentClaim, FitmentGraph, FitmentGate, FitmentDecision
│   │   ├── feed/               # FeedField, FeedProduct, FeedSchema, FeedBuilder, FeedGate, BuiltFeed
│   │   └── service/            # AuditCatalog, ChannelRuleValidator
│   ├── application/
│   │   ├── port/               # CatalogReader, ChannelRulesReader, EnrichmentReader, FitmentReader, FeedReader, FeedSchemaReader, ReportWriter, FeedWriter
│   │   ├── usecase/            # AuditCatalogUseCase, CatalogQueryUseCase
│   │   └── error/              # InputException
│   ├── adapter/
│   │   ├── inbound/cli/        # Cli, Main
│   │   ├── inbound/mcp/        # McpServer (JSON-RPC over stdio), CatalogTools
│   │   └── outbound/
│   │       ├── catalog/        # CSV, JSON, JSONL readers + CompositeCatalogReader
│   │       ├── channels/       # JSON channel rules reader
│   │       ├── enrichment/     # JSON enrichment reader
│   │       ├── fitment/        # JSON fitment reader
│   │       ├── feed/           # JSON feed reader, schema reader, feed writer
│   │       └── report/         # JSON, CSV, HTML report writers
│   └── config/                 # AppConfig composition root
├── src/test/kotlin/auditor/    # domain + adapter + CLI tests
├── samples/                    # sample catalog, channels, enrichment, fitment, feed, feed schema
├── docs/                       # hero image and docs
├── build.gradle.kts
├── settings.gradle.kts
└── Makefile
```

**Dependency direction:** `adapter → application → domain`.

| Layer | Responsibility | Knows about |
|---|---|---|
| `domain` | Models, GTIN rules, enrichment evidence, fitment graph, feed builder, gates, audit service, scorecard | Nothing but Kotlin/JDK |
| `application` | Use case and ports | Domain + port interfaces + `java.nio.file` |
| `adapter` | CLI, file readers, report and feed writers | Application ports + domain models |
| `config` | Composition root | Adapters + use case |

The domain has no `kotlinx.serialization` annotations, no `java.nio.file` imports and no CLI
types. A future browser demo or HTTP API can reuse the same domain without changing the core; the
use case is JVM-bound because it reads and writes files through `java.nio.file`.

## Input formats

### Catalog (CSV, JSON, JSONL)

`id` and `name` are required; `gtin` and `category` are optional.

```csv
id,name,gtin,category
BP-42,Brake pad BP-42,4006381333931,auto-parts
```

JSON can be an array of products or an object with a `products` array:

```json
{
  "products": [
    {"id": "BP-42", "name": "Brake pad BP-42", "gtin": "4006381333931", "category": "auto-parts"}
  ]
}
```

JSONL is one product object per line:

```json
{"id": "BP-42", "name": "Brake pad BP-42", "gtin": "4006381333931", "category": "auto-parts"}
```

`id` and `name` are trimmed; blank or duplicate product IDs are rejected. Unknown JSON keys are
rejected so a typo cannot silently disable a rule. CSV supports quoted fields, embedded newlines
and a UTF-8 BOM. Malformed input fails loudly with a clear error and exit code `2`.

### Channel rules (`--channels`)

```json
{
  "channels": [
    {
      "id": "google-merchant",
      "name": "Google Merchant Center",
      "requireGtin": true,
      "allowMissingGtin": false,
      "allowReserved": false,
      "allowCoupon": false,
      "requiredAttributes": ["material"],
      "requireFitment": false
    }
  ]
}
```

| Field | Meaning |
|---|---|
| `requireGtin` | A missing GTIN is a NO-GO when `allowMissingGtin` is false. |
| `allowMissingGtin` | A missing GTIN is a GO; cannot be combined with `requireGtin: true`. |
| `allowReserved` | Allow GTINs in reserved ranges (prefix `02`, `04` or `2`). |
| `allowCoupon` | Allow GTINs in coupon ranges (prefix `05`, `98` or `99`). |
| `requiredAttributes` | Attributes that must have accepted evidence for this channel. |
| `requireFitment` | Require at least one fitment claim for this channel. |

Present GTINs are always checked for length and check digit, even when missing GTINs are allowed.
Contradictory rules (for example `requireGtin: true` with `allowMissingGtin: true`) are rejected
at load time.

### Enrichment evidence (`--enrichment`)

```json
{
  "asOf": "2026-12-29",
  "attributeRules": [
    {"attribute": "material", "maxAgeDays": 365},
    {"attribute": "weight", "expectedUnit": "kg", "maxAgeDays": 365}
  ],
  "proposals": [
    {
      "productId": "BP-42",
      "attribute": "material",
      "value": "Ceramic",
      "source": "supplier spec sheet",
      "observedAt": "2026-11-01"
    }
  ]
}
```

`asOf` is required when any attribute rule uses `maxAgeDays`; staleness is evaluated against that
fixed date so the audit stays deterministic. `observedAt` is an ISO date (`YYYY-MM-DD`).

### Fitment graph (`--fitment`)

```json
{
  "edges": [
    {
      "productId": "BP-42",
      "year": 2015,
      "make": "Volkswagen",
      "model": "Golf VII",
      "engine": "2.0 TDI",
      "position": "front",
      "source": "manufacturer sheet"
    }
  ],
  "claims": [
    {
      "productId": "BP-42",
      "year": 2015,
      "make": "Volkswagen",
      "model": "Golf VII",
      "engine": "2.0 TDI",
      "position": "front"
    }
  ]
}
```

Dimensions are optional; a claim only requires the dimensions it specifies. An edge covers a claim
when it matches the product and every dimension the claim specifies, and the edge has a source.

### Feed fields (`--feed`) and feed schema (`--feed-schema`)

```json
{
  "products": [
    {
      "productId": "BP-42",
      "fields": [
        {"name": "title", "value": "Brake pad BP-42", "source": "catalog"},
        {"name": "gtin", "value": "4006381333931", "source": "catalog"},
        {"name": "material", "value": "Ceramic", "source": "supplier spec sheet"},
        {"name": "weight", "value": "1.2", "source": null}
      ]
    }
  ]
}
```

```json
{
  "schemas": [
    {
      "channelId": "google-merchant",
      "requiredFields": ["title", "gtin", "material"],
      "allowedFields": ["title", "gtin", "material", "weight"]
    }
  ]
}
```

A field is mapped only when it has both a value and a source and, when a schema is present, is
allowed by the schema. Fields without a source are dropped as `unbacked`; fields outside
`allowedFields` are dropped as `not-in-schema`. Every required field must be mapped.

## Gates

### Identity gate

- GTIN-8/12/13/14 length and GS1 mod-10 check digit.
- Reserved ranges (`02`, `04`, `2`) and coupon ranges (`05`, `98`, `99`).
- Per-channel rules: `requireGtin`, `allowMissingGtin`, `allowReserved`, `allowCoupon`.
- Rules: `GTIN_MISSING`, `GTIN_FORMAT`, `GTIN_LENGTH`, `GTIN_CHECK_DIGIT`, `GTIN_RESERVED`,
  `GTIN_COUPON`.

### Attributes gate

- **R1 unsupported** — the proposal has no source.
- **R2 conflicting** — two sourced proposals for the same product and attribute disagree in value
  or unit.
- **R3 stale** — the observation is older than `maxAgeDays` relative to `asOf`, is dated after
  `asOf`, or has no observation date when staleness is checked.
- **R4 unit mismatch** — the unit differs from `expectedUnit` (case-insensitive).
- **R5 missing required attribute** — the channel requires an attribute with no accepted evidence
  (`ATTRIBUTE_MISSING`).

Accepted entries form the evidence chain: `source → attribute = value [unit]`. Rejected entries
carry the rule and the reason.

### Relationships gate

- Dimensions: `year`, `make`, `model`, `engine`, `position`.
- A claim is **FITS** only when a covering edge exists and has a source.
- Otherwise it is **UNKNOWN** with the missing dimension: `part`, `year`, `make`, `model`,
  `engine`, `position` or `source`.
- `requireFitment` makes a missing claim a NO-GO (`FITMENT_MISSING`); an unproven claim is
  `FITMENT_UNKNOWN`.

### Channels gate

- Maps fields with value and source; drops unbacked fields and fields not in `allowedFields`.
- Validates the built feed against the channel schema; missing required fields fail with
  `FEED_REQUIRED_FIELD_MISSING`.
- `feed.json` records every mapped and dropped field with its provenance or drop reason.

## Reports

| File | Contents |
|---|---|
| `report.json` | Machine-readable results, per-gate checks, scorecard, evidence chain and feed |
| `report.csv` | One row per product × channel with per-gate verdict columns |
| `report.html` | Standalone summary with scorecard, results, evidence chain and feed |
| `feed.json` | Built feed per product × channel with mapped/dropped fields and missing required fields |

Output is deterministic for the same invocation: no timestamps or network access. The report
records the catalog path as passed on the command line, so relative and absolute paths produce
different `catalog` values. HTML output escapes catalog values. The output directory is not
cleaned; selected report files are overwritten, and a stale `feed.json` is removed when no feed or
schema is configured.

## Exit codes

| Code | Meaning |
|---|---|
| `0` | Every product × channel check passed |
| `1` | At least one product × channel check failed |
| `2` | Invalid arguments or input |

Use it in CI:

```bash
make build
build/install/catalog-trust-auditor/bin/catalog-trust-auditor \
  --catalog catalog.csv \
  --channels channels.json \
  --enrichment enrichment.json \
  --fitment fitment.json \
  --feed feed.json \
  --feed-schema feed-schema.json \
  --out reports \
  --format all
```

A non-zero exit fails the pipeline; `reports/` can be uploaded as build artifacts.

## Sample data

`samples/catalog.csv`, `samples/catalog.json` and `samples/catalog.jsonl` contain the same nine
products:

| Product | GTIN | Attributes | Fitment | Feed |
|---|---|---|---|---|
| BP-42 | valid GTIN-13 | accepted material | FITS | weight dropped (unbacked) |
| BP-43 | invalid check digit | R1 unsupported | UNKNOWN missing source | material dropped |
| BP-44 | valid GTIN-8 | accepted material | FITS | all required mapped |
| BP-45 | invalid length | R4 unit mismatch | UNKNOWN missing part | all required mapped |
| BP-46 | missing GTIN | R2 conflicting | UNKNOWN missing model | gtin dropped |
| BP-47 | reserved range | accepted material | no claim | all required mapped |
| BP-48 | coupon range | no proposal (missing required material) | no claim | all required mapped |
| BP-49 | valid GTIN-12 | accepted material | no claim | all required mapped |
| BP-50 | valid GTIN-14 | R3 stale | no claim | all required mapped |

`samples/channels.json` defines three channels: Google Merchant Center (requires material),
Internal PIM (allows missing, reserved and coupon GTINs; no attribute or fitment requirement) and
Marketplace (requires material and fitment).

## Testing

```bash
make test
```

The auditor has **172 tests** covering GTIN rules, enrichment rules, fitment graph, feed builder,
readers, report writers, CLI, MCP tools and malformed input. Dependencies are locked in `gradle.lockfile` and
verified by `gradle/verification-metadata.xml`. CI runs the tests, builds the distribution,
smoke-runs the sample catalog, and runs secret, dependency and SAST scans plus SBOM generation.

## Design principles

- **Deterministic** — same input, same output; no timestamps, no network.
- **Fail closed on required data** — missing or invalid identity, evidence, fitment or feed data
  is NO-GO when the channel or schema requires it; optional inputs that are absent pass only when
  the channel does not require them.
- **Rule and reason** — every NO-GO names the rule and a reason; most messages include the
  offending value.
- **Evidence chain** — accepted attributes cite their source; rejected proposals say why.
- **Provenance** — fitment edges and feed fields carry their source.
- **No silent drops** — unbacked feed fields are dropped with a reason, not guessed.
- **Pure domain** — the core has no I/O, serialization or framework imports.
- **Replaceable adapters** — CSV/JSON/JSONL readers and JSON/CSV/HTML writers sit behind ports.

## Roadmap

This is the four-gate slice of the Catalog Trust Auditor. Next:

- **MCP resources and prompts** — expose the catalog as resources and a few prompt templates.
- **Browser demo** — run the same rules on the sample catalog in the browser.
- **More enrichment rules** — allowed value sets and cross-field consistency.
- **Feed schema types** — validate field types and formats, not only required/allowed fields.
- **Project page and blog post** — walk through a failing catalog.

## Status

Prototype — all four gates (identity, attributes, relationships, channels), the CLI, reports,
feed builder and the read-only MCP server are implemented and tested. See
[CHANGELOG.md](CHANGELOG.md) for the v0.1.0 release.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for build, test and pull-request guidance. The public home
is GitHub; the Forgejo repository is a private mirror. Report security issues privately as
described in [SECURITY.md](SECURITY.md).

## License

Apache License 2.0 — see [LICENSE](LICENSE).

Copyright 2026 Marouan Abbessi.
