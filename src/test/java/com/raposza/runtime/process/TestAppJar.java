// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.runtime.process;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * A runnable jar for the app tests, compiled and packed by the test itself so
 * that nothing binary is committed. The app answers on `/health` at the port
 * `server.port` names and prints what it was handed.
 *
 * `test.mode`: `ok` answers 200, `unhealthy` answers 503, `die` exits with 3
 * before it listens.
 *
 * Author Claude/bentzn
 * Generated 2026-12-15T14:11:18Z
 */
final class TestAppJar {

    /** The variable the test app prints, so a test can see that it arrived. */
    static final String STR_VARIABLE = "TEST_HANDED_OVER";

    private static final String STR_SOURCE = """
            import com.sun.net.httpserver.HttpServer;

            import java.net.InetAddress;
            import java.net.InetSocketAddress;

            public class TestApp {

                public static void main(String[] arrArg) throws Exception {
                    String strMode = System.getProperty("test.mode", "ok");
                    System.out.println("mode=" + strMode);
                    System.out.println("greeting=" + System.getProperty("test.greeting"));
                    System.out.println("handed=" + System.getenv("TEST_HANDED_OVER"));
                    System.out.flush();
                    if ("die".equals(strMode)) {
                        System.out.println("dying on purpose");
                        System.out.flush();
                        System.exit(3);
                    }
                    int nStatus = "unhealthy".equals(strMode) ? 503 : 200;
                    int nPort = Integer.parseInt(System.getProperty("server.port"));
                    HttpServer server = HttpServer.create(
                            new InetSocketAddress(InetAddress.getByName("127.0.0.1"), nPort), 0);
                    server.createContext("/health", exchange -> {
                        exchange.sendResponseHeaders(nStatus, -1);
                        exchange.close();
                    });
                    server.start();
                    System.out.println("serving");
                    System.out.flush();
                }
            }
            """;


    private TestAppJar() {
    }


    /**
     * @param dirTemp where to work
     * @return the runnable jar
     * @throws IOException when it cannot be written
     */
    static Path build(Path dirTemp) throws IOException {
        Path dirSource = Files.createDirectories(dirTemp.resolve("testapp-src"));
        Path dirClasses = Files.createDirectories(dirTemp.resolve("testapp-classes"));
        Path fileSource = dirSource.resolve("TestApp.java");
        Files.writeString(fileSource, STR_SOURCE, StandardCharsets.UTF_8);

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null)
            throw new IllegalStateException("the app tests need a JDK, not a JRE");
        // --release 21: the child is whichever java is first on the PATH,
        // which need not be the JVM that runs the tests.
        int nResult = compiler.run(null, null, null, "--release", "21", "-d",
                dirClasses.toString(), fileSource.toString());
        if (nResult != 0)
            throw new IllegalStateException("the test app did not compile");

        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "TestApp");
        Path fileJar = dirTemp.resolve("testapp.jar");
        try (OutputStream outFile = Files.newOutputStream(fileJar);
                JarOutputStream outJar = new JarOutputStream(outFile, manifest);
                DirectoryStream<Path> stream = Files.newDirectoryStream(dirClasses, "*.class")) {
            for (Path fileClass : stream) {
                outJar.putNextEntry(new JarEntry(fileClass.getFileName().toString()));
                Files.copy(fileClass, outJar);
                outJar.closeEntry();
            }
        }
        return fileJar;
    }


    /**
     * @return a port that was free a moment ago
     * @throws IOException when none can be had
     */
    static int nFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }


    /**
     * @param strName the app's name
     * @param fileJar the jar {@link #build} made
     * @param dirTemp where its working directory goes
     * @param strMode `ok`, `unhealthy` or `die`
     * @param lstDependsOn the apps it waits for
     * @return a spec on a free port, with one property and one variable
     * @throws IOException when no port can be had
     */
    static AppSpec spec(String strName, Path fileJar, Path dirTemp, String strMode,
            List<String> lstDependsOn) throws IOException {
        int nPort = nFreePort();
        Map<String, String> mapProperty = new LinkedHashMap<>();
        mapProperty.put("server.port", String.valueOf(nPort));
        mapProperty.put("test.mode", strMode);
        mapProperty.put("test.greeting", "hello");
        return new AppSpec(strName, fileJar, dirTemp.resolve("work-" + strName + "-" + nPort), 64,
                mapProperty, Map.of(STR_VARIABLE, strHandedOver(strName)),
                URI.create("http://127.0.0.1:" + nPort + "/health"), lstDependsOn);
    }


    /**
     * @param strName the app's name
     * @return the value {@link #spec} hands that app in its environment
     */
    static String strHandedOver(String strName) {
        return String.join("-", "open", "sesame", strName);
    }
}
