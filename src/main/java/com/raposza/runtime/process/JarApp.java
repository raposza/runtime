// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.process;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * A runnable jar as a {@link ManagedProcess}: `java [-Xmx] -Dkey=value ...
 * -jar <jar>`, ready when its health URL answers 200.
 *
 * READINESS IS THE HEALTH URL AND NOTHING ELSE. No line of the output counts:
 * an application that logs "Started" has said that it believes it is up, and
 * the health URL is what a consumer will actually call. The question is asked
 * only while the process is alive, so a 200 from something else that holds
 * the port is not taken for this app once this app has died - while it is
 * alive and has not bound the port yet, it is.
 *
 * THE PROPERTIES ARE SORTED BY NAME on the command line, so two starts of the
 * same spec log the same line.
 *
 * Author Claude/bentzn
 * Generated 2026-12-15T14:11:18Z
 */
public final class JarApp extends ManagedProcess {

    private static final Duration TIMEOUT_HEALTH = Duration.ofSeconds(2);

    private static final int CNT_TAIL_IN_ERROR = 40;

    /**
     * One client for every app: it holds a selector thread, and a client per
     * app would hold one each. No redirect is followed, so the only request
     * ever sent is the GET on the URL the spec names.
     */
    private static final HttpClient CLIENT_HEALTH = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(TIMEOUT_HEALTH)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private final AppSpec spec;


    /**
     * @param spec what to run
     */
    public JarApp(AppSpec spec) {
        super(Objects.requireNonNull(spec, "a spec is required").strName());
        this.spec = spec;
    }


    /**
     * @return what this app runs
     */
    public AppSpec spec() {
        return spec;
    }


    @Override
    protected List<String> buildCommand() throws IOException {
        if (!Files.isRegularFile(spec.fileJar()))
            throw new IOException("no jar at " + JvmCommand.strAbsolute(spec.fileJar()));

        JvmCommand command = JvmCommand.ofJar(spec.fileJar()).heapMb(spec.nHeapMb());
        for (Map.Entry<String, String> entry : new TreeMap<>(spec.mapProperty()).entrySet()) {
            command.jvmOption("-D" + entry.getKey() + "=" + entry.getValue());
        }
        return command.build();
    }


    @Override
    protected Path workingDir() {
        return spec.dirWork();
    }


    @Override
    protected Map<String, String> environment() {
        return spec.mapSecret();
    }


    @Override
    protected boolean isReadyLine(String strLine) {
        return false;
    }


    @Override
    protected boolean isReadyOutOfBand() {
        return isRunning() && isHealthy();
    }


    /**
     * One GET on the health URL, whoever answers it. Blocks for at most the
     * connect timeout plus the request timeout, 2 s each.
     *
     * @return whether the answer was 200
     */
    public boolean isHealthy() {
        HttpRequest request = HttpRequest.newBuilder(spec.uriHealth())
                .timeout(TIMEOUT_HEALTH)
                .GET()
                .build();
        try {
            HttpResponse<Void> response = CLIENT_HEALTH.send(request,
                    HttpResponse.BodyHandlers.discarding());
            return response.statusCode() == 200;
        }
        catch (IOException ex) {
            return false;
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }


    /**
     * {@link #awaitReady} with the timeout as an error rather than a false.
     * The process is left as it is: a caller that gives up stops it.
     *
     * @param timeoutReady how long to wait for the health URL
     * @throws ProcessException when the process died while waited for, or the
     *         time passed without a 200; either way with the end of its output
     */
    public void awaitHealthy(Duration timeoutReady) {
        if (!awaitReady(timeoutReady))
            throw new ProcessException(strName + " did not answer 200 on " + spec.uriHealth()
                    + " within " + timeoutReady + "; last output:\n"
                    + String.join("\n", tail(CNT_TAIL_IN_ERROR)));
    }


    /**
     * @param timeoutReady how long to wait for the health URL
     * @throws ProcessException as {@link #start} and {@link #awaitHealthy}
     */
    public void startAndAwait(Duration timeoutReady) {
        start();
        awaitHealthy(timeoutReady);
    }


    /**
     * @param timeoutGraceful how long the running process gets to stop
     * @param timeoutReady how long to wait for the health URL afterwards
     * @throws ProcessException as {@link #startAndAwait}
     */
    public void restart(Duration timeoutGraceful, Duration timeoutReady) {
        stop(timeoutGraceful);
        startAndAwait(timeoutReady);
    }
}
