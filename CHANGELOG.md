<!-- Copyright (c) 2026 bentzn -->
<!-- SPDX-License-Identifier: Apache-2.0 -->
<!-- Author Claude/bentzn -->
<!-- Generated 2026-12-13T08:29:59Z -->
# Changelog

## 0.10.0 - 2026-12-16

A new package, `com.raposza.runtime.install`: the version and edition types
that LabNet and Raposza Tech both name. Nothing in 0.9.0 is changed or
removed.

- `VersionId`: a three-part version such as `3.5.11`, with an optional
  leading `v`, parsed strictly and ordered numerically per segment; `line()`
  is its minor line, `3.5`.
- `Edition`, an enum: `OPEN_SOURCE`, `ENTERPRISE`, `UNKNOWN`.
- `InstallException`, unchecked: what `VersionId.parse` throws on text that
  is not a three-part version.
- The three are Raposza Tech's classes of `com.raposza.canton.install`, with
  the package changed and nothing else; Tech keeps its own until it moves to
  these.

## 0.9.0 - 2026-12-15

An app supervisor in `com.raposza.runtime.process`: runnable jars started in
dependency order, each ready when its health URL answers. Nothing in 0.8.0
is changed or removed.

- `AppSpec`, a record: a name, a runnable jar, a working directory, a heap
  size, properties, secrets, a health URL and the names of the apps that
  must be ready first.
- `JarApp`, a `ManagedProcess`: `java [-Xmx] -Dkey=value ... -jar <jar>`,
  the properties sorted by name. It is ready when an HTTP GET on the health
  URL answers 200; no line of the output counts. `awaitHealthy`,
  `startAndAwait` and `restart` turn a timeout into a `ProcessException`
  with the end of the output, as a process that dies while waited for
  already was.
- `AppSupervisor`: starts a set of apps one at a time, each once the apps it
  depends on are ready, and stops them in the reverse order. It refuses two
  apps of one name, a dependency on an unknown name and a cycle before
  anything is started. A start that fails stops what it started; `stopAll`
  from another thread ends a start that is waiting. `restart` restarts one
  app and leaves the others alone.
- Secrets go to the child as environment variables, named by the caller,
  and are on no command line: not in the logged command, not in what an
  output listener is shown, and in `AppSpec.toString` by name only.
- `ManagedProcess.environment()`, new and empty by default: variables added
  to what the child inherits. Existing subclasses are not affected.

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
