# Security Policy

## Supported versions

| Version | Supported |
|---|---|
| 0.1.x | Yes |

## Reporting a vulnerability

Please do not open a public issue for security problems.

Report vulnerabilities privately through GitHub Security Advisories:
https://github.com/marouanabbessi/catalog-trust-auditor/security/advisories/new

You can also email marouan.abbessi@gmail.com with "Security" in the subject.

Include:

- a short description of the issue and its impact;
- the input file or command that reproduces it;
- the affected version or commit;
- any suggested fix or mitigation.

Do not include real credentials, personal data or production catalog data in the report.

## Scope

Catalog Trust Auditor parses untrusted local files and writes reports. Reports of interest include:

- parser crashes, hangs or path traversal on crafted CSV, JSON or JSONL input;
- validation bypasses that turn a NO-GO into a GO;
- HTML or CSV report injection (for example spreadsheet formula injection);
- dependency or build-chain issues.

The tool does not make network calls and does not execute catalog content.

## Response

This is a personal open-source project. Reports are reviewed on a best-effort basis; there is no
guaranteed response time. Please allow time for a fix before public disclosure.
