package com.mailforge.gateway.net;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LineServer {

    private static final Logger log = LoggerFactory.getLogger(LineServer.class);

    private final String name;
    private final int port;
    private final Supplier<ConnectionHandler> handlerFactory;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private ServerSocket serverSocket;

    public LineServer(String name, int port, Supplier<ConnectionHandler> handlerFactory) {
        this.name = name;
        this.port = port;
        this.handlerFactory = handlerFactory;
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        Thread.ofPlatform().name(name + "-acceptor").start(this::acceptLoop);
        log.info("{} server listening on {}", name, serverSocket.getLocalPort());
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    public void stop() throws IOException {
        serverSocket.close();
        executor.shutdownNow();
    }

    private void acceptLoop() {
        while (!serverSocket.isClosed()) {
            try {
                Socket socket = serverSocket.accept();
                executor.submit(() -> serve(socket));
            } catch (IOException e) {
                if (!serverSocket.isClosed()) {
                    log.warn("{} accept failed", name, e);
                }
            }
        }
    }

    private void serve(Socket socket) {
        try (socket;
             var in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             var out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            handlerFactory.get().handle(in, out);
        } catch (IOException e) {
            log.debug("{} connection closed: {}", name, e.getMessage());
        } catch (RuntimeException e) {
            log.error("{} connection failed", name, e);
        }
    }
}
