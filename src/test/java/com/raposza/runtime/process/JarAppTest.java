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
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * One supervised jar, against a real child JVM that serves a health URL.
 *
 * Author Claude/bentzn
 * Generated 2026-12-15T14:11:18Z
 */
class JarAppTest {

    private static final Duration WAIT_READY = Duration.ofSeconds(120);

    /**
     * Short, and every test stops its child itself: where a child does not
     * end on the polite request, each stop costs this long before the kill.
     */
    private static final Duration WAIT_STOP = Duration.ofSeconds(2);

    @TempDir
    static Path dirTemp;

    private static Path fileJar;


    @BeforeAll
    static void buildTheJar() throws IOException {
        fileJar = TestAppJar.build(dirTemp);
    }


    @Test
    void isReadyOnlyOnceTheHealthUrlAnswers200() throws IOException {
        try (JarApp app = new JarApp(TestAppJar.spec("one", fileJar, dirTemp, "ok", null))) {
            assertFalse(app.isReady());
            app.startAndAwait(WAIT_READY);
            assertTrue(app.isRunning());
            assertTrue(app.isReady());
            assertTrue(app.tail().contains("greeting=hello"), app.tail().toString());

            app.stop(WAIT_STOP);
            assertFalse(app.isRunning());
            assertFalse(app.isReady());
        }
    }


    @Test
    void heapAndPropertiesComeBeforeTheJar() throws IOException {
        try (JarApp app = new JarApp(TestAppJar.spec("two", fileJar, dirTemp, "ok", null))) {
            app.startAndAwait(WAIT_READY);
            List<String> lstCommand = app.lstCommandStarted();
            int idxJar = lstCommand.indexOf("-jar");
            assertEquals("-Xmx64m", lstCommand.get(1));
            assertTrue(idxJar > 0, lstCommand.toString());
            assertTrue(lstCommand.indexOf("-Dtest.greeting=hello") < idxJar, lstCommand.toString());
            assertTrue(lstCommand.indexOf("-Dtest.greeting=hello") > 0, lstCommand.toString());
            assertEquals(idxJar + 2, lstCommand.size(), "nothing follows the jar");
            app.stop(WAIT_STOP);
        }
    }


    @Test
    void aSecretReachesTheChildAndIsOnNoCommandLine() throws IOException {
        String strHanded = TestAppJar.strHandedOver("three");
        List<String> lstSeen = new CopyOnWriteArrayList<>();
        AppSpec spec = TestAppJar.spec("three", fileJar, dirTemp, "ok", null);
        try (JarApp app = new JarApp(spec)) {
            app.addOutputListener(lstSeen::add);
            app.startAndAwait(WAIT_READY);

            // The child prints it, which is how the test knows it arrived.
            assertTrue(app.tail().contains("handed=" + strHanded), app.tail().toString());
            for (String strArg : app.lstCommandStarted()) {
                assertFalse(strArg.contains(strHanded), strArg);
            }
            String strCommandShown = lstSeen.get(0);
            assertTrue(strCommandShown.startsWith("$ "), strCommandShown);
            assertFalse(strCommandShown.contains(strHanded), strCommandShown);
            assertFalse(spec.toString().contains(strHanded));
            app.stop(WAIT_STOP);
        }
    }


    @Test
    void aChildThatDiesWhileWaitedForIsAnErrorWithItsOutput() throws IOException {
        try (JarApp app = new JarApp(TestAppJar.spec("four", fileJar, dirTemp, "die", null))) {
            ProcessException ex = assertThrows(ProcessException.class,
                    () -> app.startAndAwait(WAIT_READY));
            assertTrue(ex.getMessage().contains("dying on purpose"), ex.getMessage());
        }
    }


    @Test
    void anAnswerThatIsNot200RunsIntoTheTimeout() throws IOException {
        try (JarApp app = new JarApp(TestAppJar.spec("five", fileJar, dirTemp, "unhealthy", null))) {
            app.start();
            // Until it prints this it has not bound the port, and the wait
            // below is to be spent on a 503, not on a refused connection.
            Duration waitLeft = WAIT_READY;
            while (!app.tail().contains("serving") && !waitLeft.isNegative()) {
                sleep(Duration.ofMillis(100));
                waitLeft = waitLeft.minusMillis(100);
            }
            assertTrue(app.tail().contains("serving"), app.tail().toString());

            ProcessException ex = assertThrows(ProcessException.class,
                    () -> app.awaitHealthy(Duration.ofSeconds(2)));
            assertTrue(ex.getMessage().contains("did not answer 200"), ex.getMessage());
            assertTrue(app.isRunning(), "a timeout leaves the process as it is");
            assertFalse(app.isReady());
            app.stop(WAIT_STOP);
        }
    }


    @Test
    void aMissingJarFailsBeforeAnythingRuns() {
        AppSpec spec = new AppSpec("six", dirTemp.resolve("absent.jar"), dirTemp.resolve("work-six"),
                0, null, null, URI.create("http://127.0.0.1:1/health"), null);
        try (JarApp app = new JarApp(spec)) {
            ProcessException ex = assertThrows(ProcessException.class, app::start);
            assertTrue(ex.getCause().getMessage().contains("absent.jar"), ex.getCause().getMessage());
            assertFalse(app.isRunning());
        }
    }


    @Test
    void restartBringsItBack() throws IOException {
        try (JarApp app = new JarApp(TestAppJar.spec("seven", fileJar, dirTemp, "ok", null))) {
            app.startAndAwait(WAIT_READY);
            app.restart(WAIT_STOP, WAIT_READY);
            assertTrue(app.isReady());
            app.stop(WAIT_STOP);
        }
    }


    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
