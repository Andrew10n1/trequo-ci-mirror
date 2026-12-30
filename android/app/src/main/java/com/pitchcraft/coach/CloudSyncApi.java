package com.pitchcraft.coach;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class CloudSyncApi {
    private CloudSyncApi() {}

    static void push(String endpoint, String token, JSONObject backup) throws Exception {
        request(endpoint, token, "POST", backup);
    }

    static JSONObject pull(String endpoint, String token) throws Exception {
        JSONObject result = request(endpoint, token, "GET", null);
        if (!CloudSyncSafety.isValidBackup(result)) {
            throw new IllegalStateException("Sync service returned an invalid Trequo backup.");
        }
        return result;
    }

    private static JSONObject request(String endpoint, String token, String method, JSONObject payload) throws Exception {
        URL url = new URL(endpoint.trim());
        if (!"https".equalsIgnoreCase(url.getProtocol())) throw new IllegalArgumentException("Cloud sync requires an HTTPS endpoint.");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod(method);
        // Audit C-02: never forward the Bearer token across a redirect to
        // another host (every other authenticated site already refuses).
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("Accept", "application/json");
        if (token != null && !token.trim().isEmpty()) connection.setRequestProperty("Authorization", "Bearer " + token.trim());
        if (payload != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(bytes);
            }
        }
        try {
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
            // Byte-capped read: the cap must trip while reading, not after
            // readLine() has materialised one giant line (audit C-02).
            StringBuilder response = new StringBuilder();
            if (stream != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                char[] buf = new char[8192];
                int read;
                while ((read = reader.read(buf)) > 0) {
                    response.append(buf, 0, read);
                    if (response.length() > 2_000_000) throw new IllegalStateException("Sync response exceeds 2 MB.");
                }
            }
            // Status only: the error body is endpoint-controlled text and is
            // shown to the user; do not echo it (audit C-02).
            if (status < 200 || status >= 300) throw new IllegalStateException("Cloud sync failed (HTTP " + status + "). Check the endpoint in Settings.");
            return response.length() == 0 ? new JSONObject().put("ok", true) : new JSONObject(response.toString());
        } finally {
            connection.disconnect();
        }
    }
}
