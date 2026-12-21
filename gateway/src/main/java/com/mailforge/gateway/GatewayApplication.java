package com.mailforge.gateway;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GatewayApplication {

    private static final Logger log = LoggerFactory.getLogger(GatewayApplication.class);

    public static void main(String[] args) throws Exception {
        Thread.ofPlatform().name("policy-server").start(() -> serve(10040));
        log.info("mailforge-gateway started");
        serve(12345);
    }

    private static void serve(int port) {
        try (ServerSocket server = new ServerSocket(port); var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            log.info("listening on {}", port);
            while (true) {
                Socket socket = server.accept();
                executor.submit(() -> answer(socket, port));
            }
        } catch (Exception e) {
            log.error("server on port {} stopped", port, e);
            System.exit(1);
        }
    }

    private static void answer(Socket socket, int port) {
        try (socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             Writer out = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)) {
            if (port == 12345) {
                out.write("VERSION\t1\t2\nMECH\tPLAIN\tplaintext\nSPID\t1\nCUID\t1\nCOOKIE\t00000000000000000000000000000000\nDONE\n");
                out.flush();
            }
            String line;
            while ((line = in.readLine()) != null) {
                if (port == 10040 && line.isEmpty()) {
                    out.write("action=DUNNO\n\n");
                    out.flush();
                } else if (port == 12345 && line.startsWith("AUTH\t")) {
                    out.write("FAIL\t" + line.split("\t")[1] + "\n");
                    out.flush();
                }
            }
        } catch (Exception e) {
            log.debug("connection closed", e);
        }
    }
}
