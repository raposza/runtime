// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.process;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The record alone: what it refuses, what it copies and what it prints.
 *
 * Author Claude/bentzn
 * Generated 2026-12-15T14:11:18Z
 */
class AppSpecTest {

    private static final Path FILE_JAR = Path.of("app.jar");

    private static final Path DIR_WORK = Path.of("work");

    private static final URI URI_HEALTH = URI.create("http://127.0.0.1:8080/actuator/health");


    private static AppSpec spec(Map<String, String> mapProperty, Map<String, String> mapSecret,
            List<String> lstDependsOn) {
        return new AppSpec("bridge", FILE_JAR, DIR_WORK, 256, mapProperty, mapSecret, URI_HEALTH,
                lstDependsOn);
    }


    @Test
    void nullCollectionsAreEmpty() {
        AppSpec spec = spec(null, null, null);
        assertTrue(spec.mapProperty().isEmpty());
        assertTrue(spec.mapSecret().isEmpty());
        assertTrue(spec.lstDependsOn().isEmpty());
    }


    @Test
    void whatIsHandedInIsCopied() {
        Map<String, String> mapProperty = new HashMap<>();
        mapProperty.put("server.port", "8080");
        AppSpec spec = spec(mapProperty, null, null);
        mapProperty.put("later", "x");
        assertEquals(Map.of("server.port", "8080"), spec.mapProperty());
        assertThrows(UnsupportedOperationException.class,
                () -> spec.mapProperty().put("more", "x"));
    }


    @Test
    void theSecretsAreNamedAndNeverPrinted() {
        AppSpec spec = spec(Map.of("server.port", "8080"), Map.of("UNIT_TOKEN", "do-not-print"),
                List.of("mock"));
        String strPrinted = spec.toString();
        assertTrue(strPrinted.contains("UNIT_TOKEN"), strPrinted);
        assertFalse(strPrinted.contains("do-not-print"), strPrinted);
    }


    @Test
    void refusesWhatCannotBeStarted() {
        assertThrows(IllegalArgumentException.class, () -> new AppSpec(" ", FILE_JAR, DIR_WORK, 0,
                null, null, URI_HEALTH, null));
        assertThrows(IllegalArgumentException.class, () -> new AppSpec("a", null, DIR_WORK, 0,
                null, null, URI_HEALTH, null));
        assertThrows(IllegalArgumentException.class, () -> new AppSpec("a", FILE_JAR, null, 0,
                null, null, URI_HEALTH, null));
        assertThrows(IllegalArgumentException.class, () -> new AppSpec("a", FILE_JAR, DIR_WORK, -1,
                null, null, URI_HEALTH, null));
        assertThrows(IllegalArgumentException.class, () -> new AppSpec("a", FILE_JAR, DIR_WORK, 0,
                null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new AppSpec("a", FILE_JAR, DIR_WORK, 0,
                null, null, URI.create("file:///tmp/health"), null));
    }


    @Test
    void refusesANameThatWouldSplitOnTheCommandLine() {
        assertThrows(IllegalArgumentException.class,
                () -> spec(Map.of("a=b", "c"), null, null));
        assertThrows(IllegalArgumentException.class,
                () -> spec(null, Map.of(" ", "c"), null));
    }


    @Test
    void refusesToDependOnItself() {
        assertThrows(IllegalArgumentException.class, () -> spec(null, null, List.of("bridge")));
    }
}
