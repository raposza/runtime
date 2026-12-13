<!-- Copyright (c) 2026 bentzn -->
<!-- SPDX-License-Identifier: Apache-2.0 -->
<!-- Author Claude/bentzn -->
<!-- Generated 2026-12-13T08:29:59Z -->
# Changelog

## 0.8.0 - 2026-12-13

First release of `com.raposza:raposza-runtime` as a library of its own, on
Maven Central. 0.7.0 was not released: Raposza Tech's tag v0.7.0 builds
another jar under that coordinate.

- The base classes moved out of Raposza Tech's `raposza-platform` 0.7.0 with
  the same packages and the same coordinates:
  `com.raposza.runtime.db` (`DatabaseException`, `PostgresCoordinates`,
  `SandboxPostgres`), `com.raposza.runtime.lifecycle` (`StackService_i`),
  `com.raposza.runtime.port` (`PortClass`, `PortGuard`) and
  `com.raposza.runtime.process` (`JvmCommand`, `ManagedProcess`,
  `ProcessException`, `ProcessSettle`).
- PostgreSQL 17.12 in place of 14.22: the embedded-postgres server binaries
  (linux-amd64, linux-amd64-alpine, darwin-amd64, windows-amd64) are declared
  at 17.12.0. PostgreSQL 14 reached its end of life on 2026-11-12. A data
  directory that a PostgreSQL 14 server created does not start under 17.
- embedded-postgres 2.2.3, from 2.2.2.
- `SandboxPostgres` refuses a data directory whose `PG_VERSION` names another
  PostgreSQL major than the one it runs, naming both, before any server is
  started. Nothing is migrated.
- `com.raposza.runtime.settings.RaposzaHome`: the Raposza home directory
  (`~/.raposza`, or `%APPDATA%\raposza` on Windows) and the settings file
  `settings.properties` in it, read for every key a caller names. It is the
  part of Raposza Tech's `RaposzaSettings` that knows nothing about Canton.
- Sources and javadoc jars beside the jar; the pom carries Central's
  metadata. Released by `.github/workflows/deploy.yml`, signed with the
  project's own key.
- One module with no parent pom. Every other dependency version, plugin
  version and dependency forced into a plugin is that of Tech's
  `raposza-platform` 0.7.0.
- The enforcer rule S-2 refuses a declared dependency on `raposza-canton`,
  `raposza-sandbox` or `raposza-labnet`: this library sits below them.
