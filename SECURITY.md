<!-- Copyright (c) 2026 bentzn -->
<!-- SPDX-License-Identifier: Apache-2.0 -->
<!-- Author Claude/bentzn -->
<!-- Generated 2026-12-13T08:29:59Z -->
# Security

## Reporting a vulnerability

Write to **info@raposza.com**. Say what you found, how to reproduce it, and
what you think it lets an attacker do. You will get an acknowledgement; if the
finding is valid you will be told what is being done about it and when the fix
lands.

Please do not open a public issue for a vulnerability before it is fixed.

There is no bug bounty.

## What is in scope

The library `com.raposza:raposza-runtime`: the classes under
`src/main/java/com/raposza/runtime/`, its `pom.xml`, and `test.sh` and
`.github/workflows/deploy.yml`, which build, test and release it.

**Not in scope:** embedded-postgres and the PostgreSQL binaries it carries, the
PostgreSQL JDBC driver and SLF4J. Report anything in them to their
maintainers. The programs that use this library - Raposza Sandbox and LabNet -
have their own `SECURITY.md`.

## Supported versions

Only the newest release. There are no maintenance branches and no backports; a
fix arrives as a new version.

## When this was last reviewed

**Reviewed 2026-12-16 for 0.10.0**, against the tree as it stands. New since
the review before it: the package `com.raposza.runtime.install` - `VersionId`,
`Edition` and `InstallException`. They are value types: `VersionId` parses a
string the caller gives it, at most nine digits a segment, and the three
read no file, start no process and open no socket. The model below is
unchanged.

The review before it was 2026-12-15 for 0.9.0: the app supervisor - a
child's environment, properties on its command line, and an HTTP GET on a
health URL. Before that, 2026-12-13 for 0.8.0, the first of the library as
an artifact of its own. Until 2026-12-11 the same classes were part of
Raposza Tech and covered by its review, the last of which was 2026-12-05 for
Tech 0.7.0.

## The short statement of the model

**raposza-runtime is a library for developer tooling on a workstation and it
is not hardened.** It runs with the privileges of the program that loads it
and adds no boundary of its own. What it does:

* **It starts a PostgreSQL server with published test credentials.**
  `SandboxPostgres` runs PostgreSQL 17.12 from the embedded-postgres binaries
  this library declares, through embedded-postgres 2.2.3, as a
  process of the current user, on port 32101 or the port the
  caller gives. The cluster runs trust authentication, so any password is
  accepted; the coordinates it hands out are `postgres` / `postgres` on
  `localhost`. This library sets no `listen_addresses`, so the server listens
  where embedded-postgres and PostgreSQL leave it; Raposza Tech's review of
  2026-12-05 records that as `localhost`. Every `postgresql.conf` setting a
  caller passes to the constructor reaches the server unchecked and is logged.
  The embedded server runs with fsync off; each database the class creates is
  set to `synchronous_commit = on`.
* **It unpacks those binaries and executes them.** They go into
  `java.io.tmpdir` or, when that fails, into `raposza-tmp` beside the jar the
  class was loaded from. Their integrity is that of the embedded-postgres
  artifacts as Maven resolved them; nothing here checks them again. Anyone who
  can write either directory can change what runs.
* **A persistent cluster keeps everything written to it** in the data directory
  the caller names, with the umask's permissions. The library creates the
  directory's parent, not the directory. A temporary cluster is removed on
  close. Before it starts on a data directory it reads `PG_VERSION` there and
  refuses a directory another PostgreSQL major created; it changes nothing in
  it.
* **It reads one settings file and never writes it.** `RaposzaHome` reads
  `settings.properties` in `~/.raposza` (on Windows `%APPDATA%\raposza`), or
  the file the system property `raposza.settings` names, on every call, and
  the environment variable `APPDATA` and the system properties `os.name` and
  `user.home`. A value in it is used as a path as written: whoever can write
  the file decides which directories the programs that use this library work
  in.
* **After a failed start it may stop one process.** It reads the process id
  from `postmaster.pid` in the data directory and sends SIGTERM only when that
  process is alive, was not alive before the attempt, is not this JVM, and its
  command contains `postgres` where the platform reports a command.
* **It starts any command a caller builds.** `ManagedProcess` runs the
  caller's argument list with `ProcessBuilder` - no shell - in a working
  directory it creates, and the child inherits the environment of the JVM,
  plus the variables the subclass returns from `environment()`, which this
  library neither logs nor shows to a listener. The
  full command line is logged at INFO and sent to every output listener unless
  the subclass overrides `lstCommandForLog`: a credential on a command line is
  in the log unless the subclass elides it. The last 500 lines of the child's
  output are kept in memory.
* **It starts runnable jars and asks them whether they serve.** `JarApp`
  runs `java -jar` on the jar an `AppSpec` names. The spec's properties go on
  the command line as `-Dkey=value`, so they are logged, shown to listeners
  and visible in the process listing. Its secrets go into the child's
  environment under the names the caller gives; they are on no command line,
  and `AppSpec.toString` names them without their values. That is all the
  protection there is: the child can print them, and whoever can read the
  process's environment - the same user, and root - reads them. Readiness is
  an HTTP GET on the spec's health URL with the JDK's HTTP client, every
  200 ms while a start is waited for and once per `isReady()` call, 2 s to
  connect and 2 s to answer, no redirect followed, the body discarded. Status
  200 counts, from whatever answers at that URL while the child is alive.
  `AppSupervisor` starts a set of such apps in dependency order and stops
  them in reverse; it adds nothing to the above.
* **`JvmCommand` names `java` without a path**, so the child is whichever
  `java` comes first on the `PATH` it inherits.
* **`PortGuard` binds each port it checks on the loopback interface for an
  instant**, with `SO_REUSEADDR`, and closes it. Nothing in the library keeps
  a port open.
* **The library names no remote host.** Its JDBC connections go to
  `localhost`. Its one other network call is the health GET above, to the URL
  the caller gives - `http` or `https`, any host - and it sends nothing with
  it.

## Dependencies

| Dependency | Version | Scope |
| --- | --- | --- |
| `org.slf4j:slf4j-api` | 2.0.16 | compile |
| `io.zonky.test:embedded-postgres` | 2.2.3 | compile - starts the PostgreSQL server |
| `io.zonky.test.postgres:embedded-postgres-binaries-linux-amd64`, `-linux-amd64-alpine`, `-darwin-amd64`, `-windows-amd64` | 17.12.0 | runtime - the PostgreSQL 17.12 server binaries |
| `org.postgresql:postgresql` | 42.7.13 | compile - JDBC, used directly by `SandboxPostgres` |
| `org.junit.jupiter:junit-jupiter` | 5.11.3 | test |

## How a release is built

The build declares no repository, states every plugin version and bans
dynamic and SNAPSHOT versions (the enforcer execution `supply-chain`). Before
a release every dependency and plugin, the signing plugin included, is listed
with its hash, checked against advisories and approved, on the Superuser++
server. The release tag on `github.com/raposza/runtime` starts
`.github/workflows/deploy.yml`: every action pinned by commit, one Maven
checked against Apache's SHA-512, the tag held equal to the pom's version,
the tests, then a signed upload to the Maven Central portal with the
project's own key. The job waits for the maintainer's approval before it sees
a secret, and the upload waits in the portal until he publishes it.
