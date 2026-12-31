# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- MCP server over stdio (`--mcp`): read-only tools `search_products`, `get_product`,
  `validate_gtin`, `check_channel_readiness`, `explain_attribute`, `find_fitment` and
  `audit_catalog`, speaking JSON-RPC 2.0 (`initialize`, `ping`, `tools/list`, `tools/call`).
- `CatalogQueryUseCase` for the read operations over a loaded audit, and
  `AuditCatalogUseCase.load` so adapters can audit without writing report files.
- 17 MCP tests covering the protocol, tool results, tool errors and the `--mcp` CLI wiring.

## [0.1.0] - 2026-12-29

### Added

- Identity gate: GTIN-8/12/13/14 length and GS1 mod-10 check digit, reserved and coupon ranges,
  per-channel GTIN rules.
- Attributes gate: enrichment evidence contract with R1 unsupported, R2 conflicting, R3 stale or
  future-dated, R4 unit mismatch and R5 missing required attribute.
- Relationships gate: fitment graph with year/make/model/engine/position dimensions and edge
  provenance.
- Channels gate: feed builder with per-field provenance and per-channel schema validation.
- CLI with CSV, JSON and JSONL catalog readers, optional enrichment, fitment, feed and feed-schema
  inputs, and JSON, CSV, HTML and `feed.json` outputs.
- Sample catalog, channel rules, enrichment, fitment, feed and feed-schema data.
- 155 tests covering the domain, adapters, report writers and CLI failure paths.
- Apache-2.0 license, security policy, contribution guide, code of conduct and CI workflow.

[0.1.0]: https://github.com/marouanabbessi/catalog-trust-auditor/releases/tag/v0.1.0
