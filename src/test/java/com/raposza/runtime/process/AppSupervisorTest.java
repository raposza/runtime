// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.process;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The order and the refusals without a process, then the same against real
 * child JVMs.
 *
 * Author Claude/bentzn
 * Generated 2026-12-15T14:11:18Z
 */
class AppSupervisorTest {

    private static final Duration WAIT_READY = Duration.ofSeconds(120);

    /** Short: where a child does not end on the polite request, each stop costs this long. */
    private static final Duration WAIT_STOP = Duration.ofSeconds(2);

    @TempDir
    static Path dirTemp;

    private static Path fileJar;


    @BeforeAll
    static void buildTheJar() throws IOException {
        fileJar = TestAppJar.build(dirTemp);
    }


    /** A spec that is never started: only its name and its dependencies count. */
    private static AppSpec named(String strName, String... arrDependsOn) {
        return new AppSpec(strName, Path.of(strName + ".jar"), Path.of("work-" + strName), 0, null,
                null, URI.create("http://127.0.0.1:1/health"), List.of(arrDependsOn));
    }


    @Test
    void dependenciesComeFirstAndTheGivenOrderDecidesTheRest() {
        AppSupervisor supervisor = new AppSupervisor(List.of(named("web", "bridge", "mock"),
                named("bridge"), named("mock"), named("api", "bridge")));
        assertEquals(List.of("bridge", "mock", "web", "api"), supervisor.lstStartOrder());
        assertEquals(List.of("api", "web", "mock", "bridge"), supervisor.lstStopOrder());
        assertEquals("bridge", supervisor.lstApp().get(0).name());
    }


    @Test
    void refusesACycle() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new AppSupervisor(List.of(named("a", "b"), named("b", "c"), named("c", "a"),
                        named("free"))));
        assertTrue(ex.getMessage().contains("cycle"), ex.getMessage());
        assertFalse(ex.getMessage().contains("free"), ex.getMessage());
    }


    @Test
    void refusesAnUnknownName() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new AppSupervisor(List.of(named("a", "nobody"))));
        assertTrue(ex.getMessage().contains("nobody"), ex.getMessage());
    }


    @Test
    void refusesTwoAppsOfOneNameAndNoAppAtAll() {
        assertThrows(IllegalArgumentException.class,
                () -> new AppSupervisor(List.of(named("a"), named("a"))));
        assertThrows(IllegalArgumentException.class, () -> new AppSupervisor(List.of()));
        AppSupervisor supervisor = new AppSupervisor(List.of(named("a")));
        assertThrows(IllegalArgumentException.class, () -> supervisor.app("b"));
    }


    @Test
    void startsEachAppOnceTheOnesBeforeItAreReady() throws IOException {
        List<String> lstStarted = new CopyOnWriteArrayList<>();
        Map<String, Boolean> mapReadyBefore = new ConcurrentHashMap<>();
        try (AppSupervisor supervisor = new AppSupervisor(List.of(
                TestAppJar.spec("front", fileJar, dirTemp, "ok", List.of("middle")),
                TestAppJar.spec("middle", fileJar, dirTemp, "ok", List.of("back")),
                TestAppJar.spec("back", fileJar, dirTemp, "ok", null)))) {
            supervisor.addOutputListener((strName, strLine) -> {
                if (!strLine.startsWith("$ "))
                    return;
                lstStarted.add(strName);
                if ("middle".equals(strName))
                    mapReadyBefore.put(strName, supervisor.app("back").isReady());
                if ("front".equals(strName))
                    mapReadyBefore.put(strName, supervisor.app("middle").isReady());
            });

            supervisor.startAll(WAIT_READY);
            assertEquals(List.of("back", "middle", "front"), lstStarted);
            assertEquals(Map.of("middle", true, "front", true), mapReadyBefore);
            for (JarApp app : supervisor.lstApp()) {
                assertTrue(app.isReady(), app.name());
            }

            supervisor.restart("middle", WAIT_STOP, WAIT_READY);
            assertTrue(supervisor.app("middle").isReady());
            assertTrue(supervisor.app("back").isRunning());
            assertTrue(supervisor.app("front").isRunning());

            supervisor.stopAll(WAIT_STOP);
            for (JarApp app : supervisor.lstApp()) {
                assertFalse(app.isRunning(), app.name());
            }
        }
    }


    @Test
    void aFailedStartStopsWhatItStarted() throws IOException {
        try (AppSupervisor supervisor = new AppSupervisor(List.of(
                TestAppJar.spec("good", fileJar, dirTemp, "ok", null),
                TestAppJar.spec("bad", fileJar, dirTemp, "die", List.of("good"))))) {
            ProcessException ex = assertThrows(ProcessException.class,
                    () -> supervisor.startAll(WAIT_READY));
            assertTrue(ex.getMessage().contains("dying on purpose"), ex.getMessage());
            assertFalse(supervisor.app("good").isRunning());
            assertFalse(supervisor.app("bad").isRunning());
        }
    }


    @Test
    void aStopEndsAStartThatIsWaiting() throws Exception {
        try (AppSupervisor supervisor = new AppSupervisor(List.of(
                TestAppJar.spec("never", fileJar, dirTemp, "unhealthy", null)))) {
            AtomicReference<Throwable> refThrown = new AtomicReference<>();
            Thread threadStart = new Thread(() -> {
                try {
                    supervisor.startAll(WAIT_READY);
                }
                catch (RuntimeException ex) {
                    refThrown.set(ex);
                }
            }, "test-start");
            threadStart.start();

            Duration waitLeft = WAIT_READY;
            while (!supervisor.app("never").isRunning() && !waitLeft.isNegative()) {
                Thread.sleep(50);
                waitLeft = waitLeft.minusMillis(50);
            }
            assertTrue(supervisor.app("never").isRunning());

            supervisor.stopAll(WAIT_STOP);
            threadStart.join(Duration.ofSeconds(60).toMillis());
            assertFalse(threadStart.isAlive(), "the start should have ended with the stop");
            assertInstanceOf(ProcessException.class, refThrown.get());
            assertFalse(supervisor.app("never").isRunning());
        }
    }
}
