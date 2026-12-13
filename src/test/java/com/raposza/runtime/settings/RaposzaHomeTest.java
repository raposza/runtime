// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.settings;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Author Claude/bentzn
 * Generated 2026-12-13T16:00:23Z
 */
class RaposzaHomeTest {

    @TempDir
    Path dirTemp;

    private String strPropWas;


    @BeforeEach
    void keepProperty() {
        strPropWas = System.getProperty(RaposzaHome.STR_PROP_FILE);
    }


    @AfterEach
    void restoreProperty() {
        if (strPropWas == null)
            System.clearProperty(RaposzaHome.STR_PROP_FILE);
        else
            System.setProperty(RaposzaHome.STR_PROP_FILE, strPropWas);
    }


    @Test
    void theRootIsDottedUnderTheHomeDirectory() {
        assertEquals(Path.of("/home/u").resolve(".raposza").toAbsolutePath().normalize(),
                RaposzaHome.dirHomeDefault(false, "/ignored", "/home/u"));
    }


    @Test
    void onWindowsTheRootIsUnderAppData() {
        assertEquals(Path.of("/data/roaming").resolve("raposza").toAbsolutePath().normalize(),
                RaposzaHome.dirHomeDefault(true, "/data/roaming", "/home/u"));
    }


    @Test
    void onWindowsWithoutAppDataTheRootIsWhereAppDataWouldBe() {
        assertEquals(Path.of("/home/u").resolve("AppData").resolve("Roaming").resolve("raposza")
                .toAbsolutePath().normalize(),
                RaposzaHome.dirHomeDefault(true, " ", "/home/u"));
    }


    @Test
    void theSystemPropertyNamesTheFile() {
        Path file = dirTemp.resolve("elsewhere.properties");
        System.setProperty(RaposzaHome.STR_PROP_FILE, file.toString());
        assertEquals(file.toAbsolutePath().normalize(), RaposzaHome.fileSettings());
    }


    @Test
    void anAbsentFileHoldsNothing() {
        assertTrue(RaposzaHome.properties(dirTemp.resolve("absent.properties")).isEmpty());
    }


    @Test
    void dirHomeComesFromTheFile() throws IOException {
        Path dirData = dirTemp.resolve("data");
        useFile(RaposzaHome.STR_KEY_DIR_HOME, dirData.toString());
        assertEquals(dirData.toAbsolutePath().normalize(), RaposzaHome.dirHome());
    }


    @Test
    void aKeyOfTheCallersIsReadFromTheSameFile() throws IOException {
        Path dirSplice = dirTemp.resolve("splice");
        useFile("dir.splice", dirSplice.toString());
        assertEquals(dirSplice.toAbsolutePath().normalize(), RaposzaHome.dir("dir.splice", null));
    }


    @Test
    void aBlankKeyFallsBack() throws IOException {
        useFile("dir.splice", "  ");
        assertNull(RaposzaHome.dir("dir.splice", null));
    }


    private void useFile(String strKey, String strValue) throws IOException {
        Path file = dirTemp.resolve("settings.properties");
        Properties props = new Properties();
        props.setProperty(strKey, strValue);
        try (OutputStream out = Files.newOutputStream(file)) {
            props.store(out, "RaposzaHomeTest");
        }
        System.setProperty(RaposzaHome.STR_PROP_FILE, file.toString());
    }
}
