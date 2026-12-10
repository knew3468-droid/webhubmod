package dev.webhub.overlay;

import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Tiny HTTP server bound to loopback only. GET /path?key=value. Handler returns "ok" for 200, anything else = 400. */
final class LocalServer {
    interface Handler {
        String handle(String path, Map<String, String> query);
    }

    private static final String TAG = "WebHubServer";
    private final int port;
    private final Handler handler;
    private volatile boolean running;
    private ServerSocket serverSocket;

    LocalServer(int port, Handler handler) {
        this.port = port;
        this.handler = handler;
    }

    void start() {
        running = true;
        Thread t = new Thread(this::loop, "webhub-http");
        t.setDaemon(true);
        t.start();
    }

    void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException ignored) {
        }
    }

    private void loop() {
        try {
            serverSocket = new ServerSocket(port, 8, InetAddress.getByName("127.0.0.1"));
            while (running) {
                Socket s = serverSocket.accept();
                Thread t = new Thread(() -> serve(s), "webhub-conn");
                t.setDaemon(true);
                t.start();
            }
        } catch (IOException e) {
            if (running) Log.e(TAG, "Server error (port " + port + " already in use?)", e);
        }
    }

    private void serve(Socket s) {
        try (s) {
            s.setSoTimeout(2000);
            BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            String line = r.readLine();
            for (int i = 0; i < 64; i++) { // drain headers
                String h = r.readLine();
                if (h == null || h.isEmpty()) break;
            }
            String body;
            int status;
            if (line == null || !line.startsWith("GET ")) {
                status = 400;
                body = "bad request";
            } else {
                String target = line.split(" ")[1];
                String path = target;
                Map<String, String> q = new HashMap<>();
                int qi = target.indexOf('?');
                if (qi >= 0) {
                    path = target.substring(0, qi);
                    for (String kv : target.substring(qi + 1).split("&")) {
                        int e = kv.indexOf('=');
                        if (e > 0) {
                            q.put(URLDecoder.decode(kv.substring(0, e), StandardCharsets.UTF_8),
                                    URLDecoder.decode(kv.substring(e + 1), StandardCharsets.UTF_8));
                        }
                    }
                }
                body = handler.handle(path, q);
                status = "ok".equals(body) ? 200 : 400;
            }
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            String head = "HTTP/1.1 " + status + (status == 200 ? " OK" : " Bad Request") + "\r\n"
                    + "Content-Type: text/plain; charset=utf-8\r\n"
                    + "Content-Length: " + b.length + "\r\n"
                    + "Connection: close\r\n\r\n";
            OutputStream o = s.getOutputStream();
            o.write(head.getBytes(StandardCharsets.UTF_8));
            o.write(b);
            o.flush();
        } catch (Exception ignored) {
        }
    }
}
