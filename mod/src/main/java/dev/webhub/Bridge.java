package dev.webhub;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Sends commands to the companion overlay app on 127.0.0.1. Never blocks the game thread. */
public final class Bridge {
    private static final String HOST = "127.0.0.1";
    private static final int PORT = Integer.getInteger("webhub.port", 8766);

    public interface Callback {
        void done(boolean ok, String message);
    }

    private Bridge() {}

    public static String openPath(String url, Boolean desktop) {
        String p = "/open?url=" + URLEncoder.encode(url, StandardCharsets.UTF_8);
        if (desktop != null) p += "&desktop=" + (desktop ? "1" : "0");
        return p;
    }

    public static void send(String path, Callback cb) {
        Thread t = new Thread(() -> {
            boolean ok = false;
            String msg = "Aplikasi overlay tidak aktif";
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) URI.create("http://" + HOST + ":" + PORT + path).toURL().openConnection();
                c.setConnectTimeout(800);
                c.setReadTimeout(1500);
                c.setRequestMethod("GET");
                int code = c.getResponseCode();
                InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                String body = in == null ? "" : new String(in.readNBytes(256), StandardCharsets.UTF_8).trim();
                ok = code == 200;
                msg = ok ? "OK" : (body.isEmpty() ? "HTTP " + code : body);
            } catch (Exception ignored) {
                // keep default message
            } finally {
                if (c != null) c.disconnect();
            }
            if (cb != null) cb.done(ok, msg);
        }, "webhub-bridge");
        t.setDaemon(true);
        t.start();
    }
}
