# Contributing

Thanks for considering a contribution. This project is a small Kotlin/JVM CLI; keep changes focused
and easy to review.

## Requirements

- JDK 21
- `make` (or use `./gradlew` directly)
- Network access on the first build so Gradle can download the wrapper and dependencies

## Build and test

```bash
make test
make build
```

Run the sample catalog:

```bash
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

The sample exits `1` because it contains NO-GO results.

## Making a change

- Open an issue first for a behaviour change or a new rule.
- Keep the domain pure: no `java.nio.file`, serialization or CLI types in `auditor.domain`.
- Validate untrusted input at the adapter boundary and fail closed with a clear error.
- Add a test for the behaviour and for the failure path. A test that cannot fail is not a test.
- Update `README.md` when the CLI, input formats, rules or reports change.
- Do not commit secrets, credentials or real customer catalog data.

## Commits and pull requests

- Keep commits focused and describe the change in the imperative, for example
  `reject unknown JSON keys`.
- Open a pull request against `main` and describe what changed, why, and how it was verified.
- The public home is GitHub; the Forgejo repository is a private mirror. Open issues and pull
  requests on GitHub.
- Security reports go through [SECURITY.md](SECURITY.md), not a public issue.

## Dependencies

Dependencies are locked in `gradle.lockfile` and verified by `gradle/verification-metadata.xml`.
After changing a dependency, regenerate both:

```bash
./gradlew test --write-locks
./gradlew --write-verification-metadata sha256 test
```

## Releasing

1. Update `CHANGELOG.md` and the version in `build.gradle.kts`.
2. Run `make test` and `make build`.
3. Commit the release, tag it `vX.Y.Z`, and push the tag.
4. Build the distribution with `make build`, zip or tar the
   `build/install/catalog-trust-auditor` directory, and attach the archive as a release asset.

## License

By contributing, you agree that your contributions are licensed under the Apache License 2.0
(see [LICENSE](LICENSE)).
