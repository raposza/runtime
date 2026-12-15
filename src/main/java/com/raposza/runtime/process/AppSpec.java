// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.process;

import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * One application to supervise: a runnable jar, what it is started with, and
 * how to ask whether it serves.
 *
 * PROPERTIES AND SECRETS TRAVEL DIFFERENTLY, his decisions of 2026-12-15. A
 * property becomes `-Dkey=value` on the command line, which any JVM
 * application reads and which is logged and shown. A secret becomes an
 * environment variable of the child and is on no command line, so the caller
 * names the VARIABLE, not the property: `RAPOSZA_UNIT_TOKEN` rather than
 * `raposza.unit.token`. What maps one to the other is the application's own
 * business.
 *
 * NOTHING HERE KNOWS WHAT THE APPLICATION IS. The names in `lstDependsOn` are
 * names of other specs handed to the same {@link AppSupervisor}; this record
 * cannot check them and does not try.
 *
 * @param strName the app's name, unique among the apps supervised together
 * @param fileJar the runnable jar
 * @param dirWork the directory the app runs in; created if it does not exist
 * @param nHeapMb the maximum heap in MiB, or 0 to leave the JVM default alone
 * @param mapProperty system properties, name to value; null is none
 * @param mapSecret environment variables that carry secrets, variable name to
 *        value; null is none
 * @param uriHealth the http or https URL that answers 200 once the app serves
 * @param lstDependsOn the names of the apps that must be ready before this
 *        one is started; null is none
 *
 * Author Claude/bentzn
 * Generated 2026-12-15T14:11:18Z
 */
public record AppSpec(String strName, Path fileJar, Path dirWork, int nHeapMb,
        Map<String, String> mapProperty, Map<String, String> mapSecret, URI uriHealth,
        List<String> lstDependsOn) {

    public AppSpec {
        if (strName == null || strName.isBlank())
            throw new IllegalArgumentException("an app needs a name");
        if (fileJar == null)
            throw new IllegalArgumentException(strName + ": a jar is required");
        if (dirWork == null)
            throw new IllegalArgumentException(strName + ": a working directory is required");
        if (nHeapMb < 0)
            throw new IllegalArgumentException(strName + ": heap must not be negative: " + nHeapMb);
        if (uriHealth == null)
            throw new IllegalArgumentException(strName + ": a health URL is required");
        String strScheme = uriHealth.getScheme();
        if (uriHealth.getHost() == null
                || !("http".equalsIgnoreCase(strScheme) || "https".equalsIgnoreCase(strScheme)))
            throw new IllegalArgumentException(
                    strName + ": the health URL must be http or https and name a host: " + uriHealth);
        mapProperty = Map.copyOf(mapChecked(strName, "property", mapProperty));
        mapSecret = Map.copyOf(mapChecked(strName, "secret", mapSecret));
        lstDependsOn = List.copyOf(lstChecked(strName, lstDependsOn));
    }


    /**
     * The secrets are named, never shown.
     */
    @Override
    public String toString() {
        return strName + " [jar " + fileJar + ", health " + uriHealth + ", after " + lstDependsOn
                + ", properties " + new TreeSet<>(mapProperty.keySet()) + ", secrets "
                + new TreeSet<>(mapSecret.keySet()) + "]";
    }


    /**
     * @param strName the app, for the message
     * @param strKind what the entries are, for the message
     * @param map the entries, or null
     * @return the same entries, never null
     * @throws IllegalArgumentException for a name that is null, blank or holds
     *         `=`, and for a null value
     */
    private static Map<String, String> mapChecked(String strName, String strKind,
            Map<String, String> map) {
        if (map == null)
            return Map.of();
        for (Map.Entry<String, String> entry : map.entrySet()) {
            String strKey = entry.getKey();
            if (strKey == null || strKey.isBlank() || strKey.indexOf('=') >= 0)
                throw new IllegalArgumentException(strName + ": a " + strKind
                        + " needs a name without '=': " + strKey);
            if (entry.getValue() == null)
                throw new IllegalArgumentException(strName + ": the " + strKind + " " + strKey
                        + " has no value");
        }
        return map;
    }


    /**
     * @param strName the app, for the message
     * @param lst the names it depends on, or null
     * @return the same names, never null
     * @throws IllegalArgumentException for a blank name and for its own
     */
    private static List<String> lstChecked(String strName, List<String> lst) {
        if (lst == null)
            return List.of();
        for (String strOther : lst) {
            if (strOther == null || strOther.isBlank())
                throw new IllegalArgumentException(strName + ": a dependency needs a name");
            if (strOther.equals(strName))
                throw new IllegalArgumentException(strName + " depends on itself");
        }
        return lst;
    }
}
