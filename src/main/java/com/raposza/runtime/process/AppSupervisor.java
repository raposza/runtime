// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.process;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

/**
 * A set of {@link JarApp}s started in the order their dependencies ask for
 * and stopped in the reverse.
 *
 * THE ORDER IS SETTLED IN THE CONSTRUCTOR, and so are the refusals: two apps
 * of one name, a dependency on a name that is not among them, and a cycle all
 * fail before a single process exists. Among apps that are free to start, the
 * order the caller gave is kept, so the same list always starts the same way.
 *
 * ONE AT A TIME. An app is started when every app before it answers on its
 * health URL. Apps that do not depend on each other could start side by side;
 * they do not, because five JVMs starting at once on a workstation is not
 * faster where it matters and the output is no longer readable.
 *
 * A START THAT FAILS LEAVES NOTHING IT STARTED. The apps this call started
 * are stopped again, last first; an app that was already running when the
 * call began is left alone.
 *
 * {@link #stopAll} IS NOT BLOCKED BY A START. A start waits, for minutes if it
 * is told to, and the window that wants to close must not wait with it. A
 * start that sees a stop arrive ends with a {@link ProcessException}.
 *
 * Author Claude/bentzn
 * Generated 2026-12-15T14:11:18Z
 */
public final class AppSupervisor implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AppSupervisor.class);

    private static final Duration WAIT_STOP = Duration.ofSeconds(30);

    /** In start order. Never changed after the constructor. */
    private final Map<String, JarApp> mapApp;

    private final List<String> lstStartOrder;

    /** Counts {@link #stopAll} calls, so a start can tell one arrived. */
    private final AtomicInteger cntStopAsked = new AtomicInteger();


    /**
     * @param lstSpec the apps, in the order to prefer where nothing else
     *        decides
     * @throws IllegalArgumentException for no app, two apps of one name, a
     *         dependency on an unknown name, or a cycle
     */
    public AppSupervisor(List<AppSpec> lstSpec) {
        if (lstSpec == null || lstSpec.isEmpty())
            throw new IllegalArgumentException("at least one app is required");

        Map<String, AppSpec> mapSpec = new LinkedHashMap<>();
        for (AppSpec spec : lstSpec) {
            if (spec == null)
                throw new IllegalArgumentException("an app is missing from the list");
            if (mapSpec.putIfAbsent(spec.strName(), spec) != null)
                throw new IllegalArgumentException("two apps are named " + spec.strName());
        }
        for (AppSpec spec : mapSpec.values()) {
            for (String strOther : spec.lstDependsOn()) {
                if (!mapSpec.containsKey(strOther))
                    throw new IllegalArgumentException(spec.strName() + " depends on " + strOther
                            + ", which is not one of the apps");
            }
        }

        this.lstStartOrder = List.copyOf(lstOrdered(mapSpec));
        Map<String, JarApp> mapAppNew = new LinkedHashMap<>();
        for (String strName : lstStartOrder) {
            mapAppNew.put(strName, new JarApp(mapSpec.get(strName)));
        }
        this.mapApp = Collections.unmodifiableMap(mapAppNew);
    }


    /**
     * @return the app names in the order they are started
     */
    public List<String> lstStartOrder() {
        return lstStartOrder;
    }


    /**
     * @return the app names in the order they are stopped
     */
    public List<String> lstStopOrder() {
        List<String> lstOut = new ArrayList<>(lstStartOrder);
        Collections.reverse(lstOut);
        return List.copyOf(lstOut);
    }


    /**
     * @param strName an app's name
     * @return that app: its state, its tail, its output listeners
     * @throws IllegalArgumentException for a name that is not one of the apps
     */
    public JarApp app(String strName) {
        JarApp app = mapApp.get(strName);
        if (app == null)
            throw new IllegalArgumentException(strName + " is not one of the apps");
        return app;
    }


    /**
     * @return every app, in start order
     */
    public List<JarApp> lstApp() {
        return List.copyOf(mapApp.values());
    }


    /**
     * @param sink called with an app's name and one line of its output, from
     *        that app's pump thread; the line `$ <command>` that opens each
     *        start comes from the thread that starts it
     */
    public void addOutputListener(BiConsumer<String, String> sink) {
        if (sink == null)
            return;
        for (JarApp app : mapApp.values()) {
            String strName = app.name();
            app.addOutputListener(strLine -> sink.accept(strName, strLine));
        }
    }


    /**
     * Starts every app that is not running, in order, each once the apps
     * before it answer on their health URLs. Blocks.
     *
     * @param timeoutReady how long each app gets to answer 200
     * @throws ProcessException when an app will not start, dies, or does not
     *         answer in time, and when {@link #stopAll} arrives meanwhile;
     *         the apps this call started are stopped again first
     */
    public synchronized void startAll(Duration timeoutReady) {
        int cntStopAtEntry = cntStopAsked.get();
        List<JarApp> lstStarted = new ArrayList<>();
        try {
            for (JarApp app : mapApp.values()) {
                refuseWhenStopped(cntStopAtEntry, app);
                if (!app.isRunning()) {
                    lstStarted.add(app);
                    app.start();
                    // AGAIN, after the process exists: a stop that came in
                    // between the first look and the start has already
                    // passed this app and will not come back for it.
                    refuseWhenStopped(cntStopAtEntry, app);
                }
                app.awaitHealthy(timeoutReady);
            }
        }
        catch (RuntimeException ex) {
            log.warn("the start failed; stopping the {} app(s) it started", lstStarted.size());
            for (int idx = lstStarted.size() - 1; idx >= 0; idx--) {
                lstStarted.get(idx).stop(WAIT_STOP);
            }
            throw ex;
        }
    }


    /**
     * Stops every app, last started first. Safe when nothing runs, and not
     * held up by a {@link #startAll} in another thread, which it ends.
     *
     * @param timeoutGraceful how long each app gets to stop before it is
     *        killed
     */
    public void stopAll(Duration timeoutGraceful) {
        cntStopAsked.incrementAndGet();
        List<JarApp> lstAppHere = new ArrayList<>(mapApp.values());
        for (int idx = lstAppHere.size() - 1; idx >= 0; idx--) {
            lstAppHere.get(idx).stop(timeoutGraceful);
        }
    }


    /**
     * Stops one app and starts it again. The apps that depend on it are not
     * touched: whether they survive losing it for a moment is theirs to say.
     *
     * @param strName the app
     * @param timeoutGraceful how long it gets to stop
     * @param timeoutReady how long it gets to answer 200 afterwards
     * @throws IllegalArgumentException for a name that is not one of the apps
     * @throws ProcessException when it does not come back; it is left as it is
     */
    public synchronized void restart(String strName, Duration timeoutGraceful,
            Duration timeoutReady) {
        app(strName).restart(timeoutGraceful, timeoutReady);
    }


    @Override
    public void close() {
        stopAll(WAIT_STOP);
    }


    /**
     * @param cntStopAtEntry the stop count when the start began
     * @param app the app about to be started or just started
     * @throws ProcessException when a stop was asked for since
     */
    private void refuseWhenStopped(int cntStopAtEntry, JarApp app) {
        if (cntStopAsked.get() != cntStopAtEntry)
            throw new ProcessException("a stop was asked for while starting " + app.name());
    }


    /**
     * @param mapSpec the apps by name, in the caller's order, every
     *        dependency a key
     * @return the names so that each comes after everything it depends on,
     *         and otherwise in the caller's order
     * @throws IllegalArgumentException when no such order exists
     */
    private static List<String> lstOrdered(Map<String, AppSpec> mapSpec) {
        List<String> lstOrder = new ArrayList<>();
        Set<String> setPlaced = new HashSet<>();
        List<AppSpec> lstLeft = new ArrayList<>(mapSpec.values());
        while (!lstLeft.isEmpty()) {
            AppSpec specNext = null;
            for (AppSpec spec : lstLeft) {
                if (specNext == null && setPlaced.containsAll(spec.lstDependsOn()))
                    specNext = spec;
            }
            if (specNext == null) {
                List<String> lstName = new ArrayList<>();
                for (AppSpec spec : lstLeft) {
                    lstName.add(spec.strName());
                }
                throw new IllegalArgumentException("no start order exists for " + lstName
                        + ": they depend on each other in a cycle, or on an app that does");
            }
            lstLeft.remove(specNext);
            setPlaced.add(specNext.strName());
            lstOrder.add(specNext.strName());
        }
        return lstOrder;
    }
}
