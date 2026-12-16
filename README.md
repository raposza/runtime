<!-- Copyright (c) 2026 bentzn -->
<!-- SPDX-License-Identifier: Apache-2.0 -->
<!-- Author Claude/bentzn -->
<!-- Generated 2026-12-13T16:00:23Z -->
# raposza-runtime

The base library of Raposza's developer tooling: process supervision - one
process, or a set of runnable jars started in dependency order - an
embedded PostgreSQL server, a free-port guard, the stack-service lifecycle and
the Raposza home directory. Of Canton it knows only two value types, a
three-part version and an edition; Raposza Tools and LabNet build on it.

## Use

```xml
<dependency>
    <groupId>com.raposza</groupId>
    <artifactId>raposza-runtime</artifactId>
    <version>0.10.0</version>
</dependency>
```

Java 21. The PostgreSQL 17.12 server binaries for Linux and Windows on amd64
come with it, and those for macOS on amd64.

## Build

`./test.sh` builds the jar with its sources and javadoc jars and runs the
tests. It needs JDK 21 and Maven; releases are built with Maven 3.9.16.
`SandboxPostgresTest` starts a real PostgreSQL and runs only when
`RAPOSZA_IT_PG` is set:

```
RAPOSZA_IT_PG=1 ./test.sh
```

## Security

The library is not hardened, by design: `SECURITY.md` says what it does and
how to report a vulnerability.

## Licence

Apache License 2.0 - `LICENSE`.
