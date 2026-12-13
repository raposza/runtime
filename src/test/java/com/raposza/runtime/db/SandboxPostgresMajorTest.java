// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The PostgreSQL major guard, without a server: every case is refused or
 * passed before Zonky is asked for anything.
 *
 * Author Claude/bentzn
 * Generated 2026-12-13T16:00:23Z
 */
class SandboxPostgresMajorTest {

    @TempDir
    Path dirData;


    @Test
    void aDirectoryWithoutPgVersionPasses() {
        assertDoesNotThrow(() -> SandboxPostgres.requireMajor(dirData, 17));
    }


    @Test
    void theSameMajorPasses() throws IOException {
        writeVersion("17\n");
        assertDoesNotThrow(() -> SandboxPostgres.requireMajor(dirData, 17));
    }


    @Test
    void anotherMajorIsRefusedNamingBothAndTheDirectory() throws IOException {
        writeVersion("14\n");
        DatabaseException ex = assertThrows(DatabaseException.class,
                () -> SandboxPostgres.requireMajor(dirData, 17));
        assertTrue(ex.getMessage().contains("PostgreSQL 14"), ex.getMessage());
        assertTrue(ex.getMessage().contains("PostgreSQL 17"), ex.getMessage());
        assertTrue(ex.getMessage().contains(dirData.toString()), ex.getMessage());
    }


    @Test
    void aVersionThatIsNotANumberIsRefused() throws IOException {
        writeVersion("garbage\n");
        assertThrows(DatabaseException.class, () -> SandboxPostgres.requireMajor(dirData, 17));
    }


    @Test
    void startRefusesAnOldClusterBeforeAnyServer() throws IOException {
        writeVersion("14\n");
        int nPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            nPort = socket.getLocalPort();
        }
        SandboxPostgres postgres = new SandboxPostgres(nPort, Duration.ofSeconds(5), dirData);
        assertThrows(DatabaseException.class, postgres::start);
        assertEquals(false, postgres.isRunning());
    }


    @Test
    void theConstantIsTheMajorOfTheDeclaredBinaries() throws IOException {
        // Surefire runs in the project's directory, as Eclipse does.
        String strPom = Files.readString(Path.of("pom.xml"), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("<zonky\\.postgres\\.binaries\\.version>(\\d+)\\.")
                .matcher(strPom);
        assertTrue(matcher.find(), "pom.xml declares zonky.postgres.binaries.version");
        assertEquals(Integer.parseInt(matcher.group(1)), SandboxPostgres.N_PG_MAJOR);
    }


    private void writeVersion(String strContent) throws IOException {
        Files.writeString(dirData.resolve(SandboxPostgres.STR_FILE_PG_VERSION), strContent,
                StandardCharsets.ISO_8859_1);
    }
}
