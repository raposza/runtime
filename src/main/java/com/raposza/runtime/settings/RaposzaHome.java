// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.settings;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Where Raposza keeps its state on this machine, and the one settings file.
 *
 * The Canton-free part of Raposza Tech's `RaposzaSettings` - now
 * `com.raposza.settings.RaposzaSettings` in Tech's module
 * `raposza-settings` - here since
 * 2026-12-13 - his decision - so that LabNet and Tech find the same
 * directory and read the same file without LabNet depending on Tech. This
 * class knows one key, `dir.home`; every other key is the caller's, handed
 * out as written.
 *
 * <h2>The root follows the platform</h2>
 *
 * `~/.raposza`, or `%APPDATA%\raposza` on Windows - the shape the Daml and
 * DPM toolchains use there. The rule is
 * {@link #dirHomeDefault(boolean, String, String)}, separated so that a test
 * can assert it for a platform the JVM is not running on.
 *
 * <h2>The file does not move</h2>
 *
 * `settings.properties` in the default root, always, because a file cannot
 * say where it is: `dir.home` in it moves the DATA, not the file. The system
 * property `raposza.settings` names another file; tests use it.
 *
 * <h2>Reading never throws, and nothing is held</h2>
 *
 * A file that is absent or cannot be read is an empty set of settings, and a
 * key that is blank or not a path falls back per key. Every call reads the
 * file, so a change another JVM made is seen at once and there is nothing to
 * reload. Nothing here writes the file.
 *
 * Author Claude/bentzn
 * Generated 2026-12-13T16:00:23Z
 */
public final class RaposzaHome {

    private static final Logger log = LoggerFactory.getLogger(RaposzaHome.class);

    /** Points every reader at another settings file. Tests use it. */
    public static final String STR_PROP_FILE = "raposza.settings";

    public static final String STR_FILE = "settings.properties";

    /** The root where a dotted directory is the convention. */
    public static final String STR_DIR_HOME = ".raposza";

    /** The root on Windows, under `%APPDATA%`, not dotted. */
    public static final String STR_DIR_HOME_WINDOWS = "raposza";

    /** Where Windows keeps per-user application state. */
    public static final String STR_ENV_APPDATA = "APPDATA";

    /** Moves the data root; the file stays where it is. */
    public static final String STR_KEY_DIR_HOME = "dir.home";


    private RaposzaHome() {
    }


    /**
     * @return the default state root for this machine
     */
    public static Path dirHomeDefault() {
        String strOs = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return dirHomeDefault(strOs.contains("win"), System.getenv(STR_ENV_APPDATA),
                System.getProperty("user.home"));
    }


    /**
     * @param flagWindows whether the Windows layout applies
     * @param strAppData what `APPDATA` says, or null
     * @param strHome the user's home directory, or null
     * @return the state root those three describe
     */
    public static Path dirHomeDefault(boolean flagWindows, String strAppData, String strHome) {
        Path dirHomeUser = Path.of(strHome == null || strHome.isBlank() ? "." : strHome);
        if (!flagWindows)
            return dirHomeUser.resolve(STR_DIR_HOME).toAbsolutePath().normalize();
        // A Windows machine without APPDATA: the folder APPDATA would name.
        Path dirBase = strAppData == null || strAppData.isBlank()
                ? dirHomeUser.resolve("AppData").resolve("Roaming")
                : Path.of(strAppData);
        return dirBase.resolve(STR_DIR_HOME_WINDOWS).toAbsolutePath().normalize();
    }


    /**
     * @return the settings file, whether or not it exists
     */
    public static Path fileSettings() {
        String strProp = System.getProperty(STR_PROP_FILE);
        if (strProp != null && !strProp.isBlank())
            return Path.of(strProp.trim()).toAbsolutePath().normalize();
        return dirHomeDefault().resolve(STR_FILE);
    }


    /**
     * @return what the settings file holds now; empty when it is absent or
     *         cannot be read
     */
    public static Properties properties() {
        return properties(fileSettings());
    }


    /**
     * @param file the file to read; may be null or absent
     * @return what it holds; empty when it is absent or cannot be read
     */
    public static Properties properties(Path file) {
        Properties props = new Properties();
        if (file == null || !Files.isRegularFile(file))
            return props;
        try (InputStream in = Files.newInputStream(file)) {
            props.load(in);
        }
        catch (IOException | IllegalArgumentException ex) {
            log.warn("settings could not be read, using none: {}: {}", file, ex.getMessage());
            return new Properties();
        }
        return props;
    }


    /**
     * @return the state root: `dir.home` from the settings file, else
     *         {@link #dirHomeDefault()}
     */
    public static Path dirHome() {
        return dirOf(properties(), STR_KEY_DIR_HOME, dirHomeDefault());
    }


    /**
     * A directory a key of the settings file names - `dir.splice` for LabNet.
     *
     * @param strKey the key
     * @param dirElse what a missing, blank or unusable value gives; may be null
     * @return the directory, absolute and normalised, or dirElse
     */
    public static Path dir(String strKey, Path dirElse) {
        return dirOf(properties(), strKey, dirElse);
    }


    /**
     * @param props what was read; may be null
     * @param strKey the key; may be null
     * @param dirElse what a missing, blank or unusable value gives; may be null
     * @return the directory, absolute and normalised, or dirElse
     */
    public static Path dirOf(Properties props, String strKey, Path dirElse) {
        if (props == null || strKey == null)
            return dirElse;
        String strVal = props.getProperty(strKey);
        if (strVal == null || strVal.isBlank())
            return dirElse;
        try {
            return Path.of(strVal.trim()).toAbsolutePath().normalize();
        }
        catch (InvalidPathException ex) {
            log.warn("{} is not a path, keeping {}: {}", strKey, dirElse, ex.getMessage());
            return dirElse;
        }
    }
}
