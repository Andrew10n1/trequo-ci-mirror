package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class CoachApi {
    private CoachApi() {}

    /**
     * A non-2xx tutor response, carrying the real HTTP status (bugscan
     * lane 2). Retry decisions must use this type, never message matching:
     * server-supplied error text containing "HTTP 401" on another status
     * used to trigger a token clear + re-mint + duplicate retry.
     */
    static final class HttpStatusException extends IllegalStateException {
        final int status;
        HttpStatusException(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    /** A tutor reply is a few KB. Cap every response body (whole-JSON,
        streamed and token mint) so a broken/hostile endpoint cannot OOM
        the process with an unbounded readLine loop. */
    static final int MAX_RESPONSE_CHARS = 1_000_000;

    /** Total streamed wire chars (deltas + the done event repeating the
     *  reply + framing). Capping only the accumulated reply left comment,
     *  blank and post-done lines unbounded: a broken/hostile endpoint
     *  could drip them forever and wedge the single Coach K queue. */
    static final int MAX_STREAM_CHARS = 2 * MAX_RESPONSE_CHARS;

    static final int CONNECT_TIMEOUT_MS = 12_000;
    /** Must exceed the proxy's own budget (api/tutor.js: 4 model attempts
     *  x 6 s idle under a 30 s maxDuration in vercel.json). The old 20 s
     *  read timeout cut off legitimate slow answers — streamed first byte
     *  included, since headers wait for the first delta — after the proxy
     *  had already spent quota, so the learner paid twice on re-ask. */
    static final int READ_TIMEOUT_MS = 40_000;
    /** Token mint is not a model call (api/token.js maxDuration is 10 s). */
    static final int MINT_READ_TIMEOUT_MS = 20_000;

    /**
     * Network failures in safe, stable words (error honesty): raw
     * IOException messages carry the endpoint host/IP and platform text
     * ("Unable to resolve host ...", "Read timed out") and some surfaces
     * show the message verbatim. The IOException type is preserved where
     * it carries meaning — CoachKAvailability.classify maps IOException
     * subtypes to OFFLINE, and classifyMessage recognises "timed out" /
     * "failed to connect" — so only the text changes, never the state.
     * A malformed endpoint URL is a setup error, not a connectivity one.
     */
    static Exception safeNetworkFailure(java.io.IOException e) {
        if (e instanceof java.net.MalformedURLException) {
            return new IllegalArgumentException(
                    "Coach K endpoint is not a valid HTTPS address. Check it in Profile > Coach K.", e);
        }
        if (e instanceof java.net.SocketTimeoutException) {
            java.net.SocketTimeoutException safe = new java.net.SocketTimeoutException(
                    "Coach K timed out waiting for an answer. Try again in a moment.");
            safe.initCause(e);
            return safe;
        }
        java.io.IOException safe = new java.io.IOException(
                "Coach K could not be reached (failed to connect). Check your connection and try again.");
        safe.initCause(e);
        return safe;
    }

    /** Bounded line reader for the streamed path (audit C-09): readLine()
        materialises a whole line before any cap can run, so one giant
        line from a broken/hostile endpoint OOMs first. Returns null at EOF. */
    private static String readBoundedLine(BufferedReader reader) throws Exception {
        StringBuilder line = new StringBuilder();
        int ch;
        boolean any = false;
        while ((ch = reader.read()) >= 0) {
            any = true;
            if (ch == '\n') break;
            if (ch != '\r') line.append((char) ch);
            if (line.length() > MAX_RESPONSE_CHARS) {
                throw new IllegalStateException("Coach K response was too large.");
            }
        }
        return any ? line.toString() : null;
    }

    private static String readCapped(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder response = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int read;
            while ((read = reader.read(buf)) > 0) {
                response.append(buf, 0, read);
                if (response.length() > MAX_RESPONSE_CHARS) {
                    throw new IllegalStateException("Coach K response was too large.");
                }
            }
        }
        return response.toString();
    }

    /** Setup diagnosis, before any request is sent. The token value itself
     *  is never part of the diagnosis — only whether one is present. */
    enum Setup {
        /** No endpoint saved: Coach K is off, nothing is sent. */
        MISSING_ENDPOINT,
        /** Endpoint present but not a valid HTTPS address. */
        INVALID_ENDPOINT,
        /** Valid endpoint that cannot mint an install token, and no token saved. */
        MISSING_TOKEN,
        /** Valid endpoint + saved token. */
        READY_WITH_TOKEN,
        /** Valid /api/tutor endpoint, no token: a per-install token is minted. */
        READY_INSTALL_TOKEN
    }

    static Setup setupState(String endpoint, String token, String installToken) {
        if (endpoint == null || endpoint.trim().isEmpty()) return Setup.MISSING_ENDPOINT;
        URL url;
        try {
            url = new URL(endpoint.trim());
        } catch (Exception e) {
            return Setup.INVALID_ENDPOINT;
        }
        if (!"https".equalsIgnoreCase(url.getProtocol())
                || url.getHost() == null || url.getHost().isEmpty()) {
            return Setup.INVALID_ENDPOINT;
        }
        boolean hasToken = (token != null && !token.trim().isEmpty())
                || (installToken != null && !installToken.trim().isEmpty());
        if (hasToken) return Setup.READY_WITH_TOKEN;
        String trimmed = endpoint.trim();
        while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        return trimmed.endsWith("/api/tutor")
                ? Setup.READY_INSTALL_TOKEN : Setup.MISSING_TOKEN;
    }

    static boolean isReady(Setup setup) {
        return setup == Setup.READY_WITH_TOKEN || setup == Setup.READY_INSTALL_TOKEN;
    }

    static String ask(String endpoint, String token, String mode, String context, String question) throws Exception {
        return ask(endpoint, token, "", "", mode, context, question);
    }

    /**
     * Per-install form of {@link #ask}: a minted install token is sent
     * instead of the legacy shared token when present, and the install id
     * travels as {@code X-Install-Id} so the proxy can quota by install
     * (audit item 4, 10 Dec 2026). The request body, timeouts and reply
     * validation are identical to the 5-argument form.
     */
    static String ask(String endpoint, String token, String installToken, String installId,
                      String mode, String context, String question) throws Exception {
        return ask(endpoint, token, installToken, installId, mode, context, question, null);
    }

    /**
     * Thread form (12 Dec 2026): {@code history} is prior [role, text] pairs
     * (user/assistant), sent before the new question. The proxy keeps the
     * last 12 non-system messages; {@link #requestBody} caps the total at
     * 12 so nothing is silently dropped server-side. Mode is normalised by
     * the caller (CoachKThreadStore.normalizeMode) so the label shown and
     * the mode sent are the same value.
     */
    static String ask(String endpoint, String token, String installToken, String installId,
                      String mode, String context, String question,
                      java.util.List<String[]> history) throws Exception {
        return ask(endpoint, token, installToken, installId, mode, context, question, history, null);
    }

    /** As above, with a stable idempotency key reused across the 401 retry. */
    static String ask(String endpoint, String token, String installToken, String installId,
                      String mode, String context, String question,
                      java.util.List<String[]> history, String idempotencyKey) throws Exception {
        try {
            JSONObject body = requestBody(mode, context, question, false, history);
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            HttpURLConnection connection = openPost(endpoint, token, installToken, installId, bytes, idempotencyKey);
            try {
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }
                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                String response = readCapped(stream);
                return presentReply(mode, replyFromResponse(response, status), question, context);
            } finally {
                connection.disconnect();
            }
        } catch (java.io.IOException e) {
            throw safeNetworkFailure(e);
        }
    }

    /**
     * FP-17 (ported 12 Dec 2026): free-text replies go through the
     * CoachIntelligenceOutput boundary before display — markup, scripts and
     * directive-shaped lines stripped, size-capped, always labelled as
     * unverified AI output. Structured replies are parsed as JSON by the
     * caller, so their text must not change. A rejected reply is never shown
     * as valid: presented() renders the honest rejection instead, and nothing
     * here is stored. The welfare notice is kept: validate() does not add it.
     * Both the whole-JSON and the streamed path return through here, so a
     * streamed free-text reply cannot bypass the boundary either. (Streamed
     * deltas shown live are transient; only this final text is presented as
     * the reply.)
     */
    static String presentReply(String mode, String reply, String question, String context) {
        if (CoachSafeguards.isStructuredMode(mode)) {
            return CoachSafeguards.presentForMode(mode, reply, question, context);
        }
        CoachIntelligenceOutput.Result validated = CoachIntelligenceOutput.validate(reply, context);
        String out = validated.presented();
        if (CoachSafeguards.touchesWelfare(question)) {
            out += "\n\n" + CoachSafeguards.WELFARE_NOTICE;
        }
        return out;
    }

    /**
     * The reply out of one proxy response body (Lane 6 deepening 5): pure, so the
     * fail-graceful path is unit-testable without a network. Every failure throws, so
     * the caller (MainActivity.coachAsk) routes it to onError and the loop reports
     * "Coach K is unavailable" — never a faked challenge:
     * <ul>
     *   <li>401: the access token was rejected (whatever the body says).</li>
     *   <li>Any other non-2xx (503 included): the body's {@code reply} string when it
     *       is a non-blank string, else the safe per-status text — an error body never
     *       reaches a challenge card as content.</li>
     *   <li>Malformed body (not JSON at all): the status is all that can be said.</li>
     *   <li>2xx with a missing, blank or non-string {@code reply} field: malformed —
     *       a number or an object in the reply field is not a reply, so it throws
     *       instead of delivering it as Coach K's words.</li>
     * </ul>
     */
    static String replyFromResponse(String body, int status) {
        if (status == 401) {
            throw new HttpStatusException(401, "Coach K rejected the access token (HTTP 401). Check the token in Profile > Coach K.");
        }
        JSONObject result;
        try {
            result = new JSONObject(body == null ? "" : body);
        } catch (org.json.JSONException e) {
            throw new HttpStatusException(status, "Coach K request failed (HTTP " + status + ").");
        }
        if (status < 200 || status >= 300) {
            Object reply = result.opt("reply");
            if (reply instanceof String && !((String) reply).trim().isEmpty()) {
                // Server text is shown to the user: cap it so a broken/hostile
                // endpoint cannot fill the screen (body cap alone is 1M chars).
                String text = ((String) reply).trim();
                throw new HttpStatusException(status, text.length() > 500 ? text.substring(0, 500) : text);
            }
            throw new HttpStatusException(status, messageForStatus(status));
        }
        Object reply = result.opt("reply");
        if (!(reply instanceof String) || ((String) reply).trim().isEmpty()) {
            throw new IllegalStateException("Coach K returned a malformed response.");
        }
        return (String) reply;
    }

    /** Short, safe text for an error status. It never carries provider details. */
    static String messageForStatus(int status) {
        switch (status) {
            case 413: return "That message is too long for Coach K. Shorten it and try again.";
            case 422: return "Coach K can't answer that request. Rephrase it and try again.";
            case 429: return "Too many Coach K requests. Wait a minute and try again.";
            case 502: return "Coach K could not finish a usable answer. Try again.";
            case 503: return "Coach K is temporarily unavailable. Try again in a moment.";
            default: return "Coach K request failed (HTTP " + status + ").";
        }
    }

    static JSONObject requestBody(String mode, String context, String question, boolean stream)
            throws org.json.JSONException {
        return requestBody(mode, context, question, stream, null);
    }

    /** The proxy request body: system guard + context, thread history (capped), the user question, the mode, stream:true only for streamed calls. Package-private for unit tests. */
    static JSONObject requestBody(String mode, String context, String question, boolean stream,
                                  java.util.List<String[]> history)
            throws org.json.JSONException {
        JSONObject system = new JSONObject()
                .put("role", "system")
                .put("content", "You are Coach K, a football coaching tutor. Mode: " + mode + ". "
                        + "Use only the recorded facts below and what the user says. If something is not recorded, say so. "
                        + "Never invent statistics, research, player data or results. Separate evidence from interpretation. "
                        + (CoachSafeguards.isStructuredMode(mode)
                        ? "Any scores are an AI estimate from the supplied evidence only. If the evidence is thin, score low and say what is missing in the feedback. Follow the required JSON format exactly. "
                        : "Be concise and ask one useful follow-up. ")
                        + ("challenger".equals(mode) ? CoachKThreadStore.challengerFormatInstruction() : "")
                        + "\n" + context);
        JSONArray messages = new JSONArray().put(system);
        if (history != null) {
            int cap = CoachKThreadStore.MAX_HISTORY_MESSAGES - 1;
            int from = Math.max(0, history.size() - cap);
            for (int i = from; i < history.size(); i++) {
                String[] pair = history.get(i);
                if (pair == null || pair.length < 2 || pair[1] == null || pair[1].trim().isEmpty()) continue;
                String role = "assistant".equals(pair[0]) ? "assistant" : "user";
                messages.put(new JSONObject().put("role", role).put("content", pair[1]));
            }
        }
        messages.put(new JSONObject().put("role", "user").put("content", question));
        JSONObject body = new JSONObject().put("messages", messages).put("mode", mode);
        if (stream) body.put("stream", true);
        return body;
    }

    /** A POST to a tutor endpoint: HTTPS only, 12 s connect / 40 s read
     *  (see {@link #READ_TIMEOUT_MS}), auth
     *  prefers the per-install token over the legacy shared token, and the
     *  install id travels as X-Install-Id when present. */
    private static HttpURLConnection openPost(String endpoint, String token, String installToken,
                                              String installId, byte[] bytes,
                                              String idempotencyKey) throws Exception {
        if (endpoint == null || endpoint.trim().isEmpty()) {
            throw new IllegalArgumentException("Set your HTTPS Coach K endpoint in Profile first.");
        }
        URL url = new URL(endpoint.trim());
        if (!"https".equalsIgnoreCase(url.getProtocol())) {
            throw new IllegalArgumentException("Coach K endpoint must use HTTPS.");
        }
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        // Authenticated POST: never follow a redirect (request properties,
        // including Authorization, can be forwarded to the redirect host).
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        if (installToken != null && !installToken.trim().isEmpty()) {
            connection.setRequestProperty("Authorization", "Bearer " + installToken.trim());
        } else if (token != null && !token.trim().isEmpty()) {
            connection.setRequestProperty("Authorization", "Bearer " + token.trim());
        }
        if (installId != null && !installId.trim().isEmpty()) {
            connection.setRequestProperty("X-Install-Id", installId.trim());
        }
        if (idempotencyKey != null && !idempotencyKey.trim().isEmpty()) {
            connection.setRequestProperty("Idempotency-Key", idempotencyKey.trim());
        }
        connection.setFixedLengthStreamingMode(bytes.length);
        return connection;
    }

    /** One parsed server-sent event from a streamed tutor reply. Pure value: a
     *  text delta, the final done reply, or an error code — never more than one. */
    static final class SseEvent {
        final String delta;
        final String doneReply;
        final String error;

        private SseEvent(String delta, String doneReply, String error) {
            this.delta = delta;
            this.doneReply = doneReply;
            this.error = error;
        }

        static SseEvent delta(String text) { return new SseEvent(text, null, null); }

        static SseEvent done(String reply) { return new SseEvent(null, reply, null); }

        static SseEvent error(String code) { return new SseEvent(null, null, code); }

        boolean isDelta() { return delta != null; }

        boolean isDone() { return doneReply != null; }

        boolean isError() { return error != null; }
    }

    /**
     * Parse one SSE line from the tutor proxy. Returns null for blank lines,
     * comments and non-data lines. A data line must be a JSON object with a
     * string {@code delta}, a {@code done:true} with a string {@code reply},
     * or a string {@code error}; anything else is not an event, so it is
     * ignored rather than delivered as Coach K's words. Pure, so the stream
     * protocol is unit-testable without a network. Uses opt() + instanceof,
     * never optString(): on Android optString() returns the literal "null"
     * for a JSON null (PR #22 fix 3).
     */
    static SseEvent parseSseEvent(String line) {
        if (line == null) return null;
        String trimmed = line.trim();
        if (!trimmed.startsWith("data:")) return null;
        String dataText = trimmed.substring(5).trim();
        if (dataText.isEmpty() || "[DONE]".equals(dataText)) return null;
        JSONObject event;
        try {
            event = new JSONObject(dataText);
        } catch (org.json.JSONException e) {
            return null;
        }
        Object delta = event.opt("delta");
        if (delta instanceof String && !((String) delta).isEmpty()) return SseEvent.delta((String) delta);
        Object error = event.opt("error");
        if (error instanceof String && !((String) error).isEmpty()) return SseEvent.error((String) error);
        if (event.optBoolean("done", false)) {
            Object reply = event.opt("reply");
            if (reply instanceof String && !((String) reply).trim().isEmpty()) return SseEvent.done((String) reply);
        }
        return null;
    }

    /**
     * Streamed form of {@link #ask}: sends {@code stream:true} and calls
     * {@code onDelta} with each text chunk as it arrives, so the column
     * fills in live instead of appearing all at once. Returns the full reply
     * through the same {@link CoachSafeguards#presentForMode} validation as
     * {@link #ask}. A proxy that answers non-SSE (an older deployment) is
     * handled by the whole-JSON path, so streaming degrades instead of
     * breaking. Any failure throws like {@link #ask} does — a truncated
     * stream never delivers partial text as a complete reply.
     */
    static String askStreamed(String endpoint, String token, String installToken, String installId,
                              String mode, String context, String question,
                              java.util.function.Consumer<String> onDelta) throws Exception {
        return askStreamed(endpoint, token, installToken, installId, mode, context, question, onDelta, null);
    }

    /** Thread form of {@link #askStreamed}: prior [role, text] history rides before the question. */
    static String askStreamed(String endpoint, String token, String installToken, String installId,
                              String mode, String context, String question,
                              java.util.function.Consumer<String> onDelta,
                              java.util.List<String[]> history) throws Exception {
        return askStreamed(endpoint, token, installToken, installId, mode, context, question,
                onDelta, history, null);
    }

    /** As above, with a stable idempotency key reused across the 401 retry. */
    static String askStreamed(String endpoint, String token, String installToken, String installId,
                              String mode, String context, String question,
                              java.util.function.Consumer<String> onDelta,
                              java.util.List<String[]> history,
                              String idempotencyKey) throws Exception {
        try {
            return askStreamedInternal(endpoint, token, installToken, installId, mode, context,
                    question, onDelta, history, idempotencyKey);
        } catch (java.io.IOException e) {
            throw safeNetworkFailure(e);
        }
    }

    private static String askStreamedInternal(String endpoint, String token, String installToken,
                                              String installId, String mode, String context,
                                              String question,
                                              java.util.function.Consumer<String> onDelta,
                                              java.util.List<String[]> history,
                                              String idempotencyKey) throws Exception {
        JSONObject body = requestBody(mode, context, question, true, history);
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection connection = openPost(endpoint, token, installToken, installId, bytes, idempotencyKey);
        connection.setRequestProperty("Accept", "text/event-stream");
        int status;
        try {
            try (OutputStream output = connection.getOutputStream()) {
                output.write(bytes);
            }
            status = connection.getResponseCode();
        } catch (Exception e) {
            connection.disconnect();
            throw e;
        }
        InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
        boolean isEventStream = false;
        String contentType = connection.getHeaderField("Content-Type");
        if (contentType != null && contentType.toLowerCase(java.util.Locale.ROOT).contains("text/event-stream")) {
            isEventStream = true;
        }
        StreamBody read;
        try {
            if (stream == null) {
                read = new StreamBody("", "", false);
            } else {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    read = readStreamBody(reader, isEventStream, status, onDelta);
                }
            }
        } finally {
            connection.disconnect();
        }
        if (status < 200 || status >= 300) {
            // Fail closed: an error status is never a reply, even if the
            // error body arrived as an event stream with a done event.
            throw new HttpStatusException(status, status == 401
                    ? "Coach K rejected the access token (HTTP 401). Check the token in Profile > Coach K."
                    : messageForStatus(status));
        }
        if (isEventStream) {
            if (!read.sawDone || read.streamed.trim().isEmpty()) {
                throw new IllegalStateException(messageForStatus(502));
            }
            return presentReply(mode, read.streamed.trim(), question, context);
        }
        return presentReply(mode, replyFromResponse(read.response, status), question, context);
    }

    /** What {@link #readStreamBody} collected: the whole-JSON body (non-SSE
     *  answers), the accumulated streamed reply, and whether done arrived. */
    static final class StreamBody {
        final String response;
        final String streamed;
        final boolean sawDone;

        StreamBody(String response, String streamed, boolean sawDone) {
            this.response = response;
            this.streamed = streamed;
            this.sawDone = sawDone;
        }
    }

    /**
     * Read one streamed (or degraded whole-JSON) response body. Extracted
     * pure over a reader so the caps and the error-status contract are
     * unit-testable without a network:
     * <ul>
     *   <li>Every wire char counts toward {@link #MAX_STREAM_CHARS} —
     *       comment, blank and post-done lines included. Counting only the
     *       accumulated reply let those drip unbounded.</li>
     *   <li>An SSE error event throws only on a 2xx status. On an error
     *       status it must not pre-empt the typed
     *       {@link HttpStatusException} the caller raises from the status:
     *       a 401 body shaped as an event stream used to surface as a
     *       generic 422, so the re-mint retry never ran.</li>
     *   <li>Deltas are shown live only on a 2xx status and never after
     *       done (fail closed, as before).</li>
     * </ul>
     */
    static StreamBody readStreamBody(BufferedReader reader, boolean isEventStream, int status,
                                     java.util.function.Consumer<String> onDelta) throws Exception {
        boolean ok = status >= 200 && status < 300;
        StringBuilder response = new StringBuilder();
        StringBuilder streamed = new StringBuilder();
        boolean sawDone = false;
        long wireChars = 0;
        String line;
        while ((line = readBoundedLine(reader)) != null) {
            wireChars += line.length() + 1L;
            if (wireChars > MAX_STREAM_CHARS) {
                throw new IllegalStateException("Coach K response was too large.");
            }
            if (!isEventStream) {
                response.append(line);
                if (response.length() > MAX_RESPONSE_CHARS) {
                    throw new IllegalStateException("Coach K response was too large.");
                }
                continue;
            }
            SseEvent event = parseSseEvent(line);
            if (event == null) continue;
            if (event.isDelta()) {
                if (sawDone) continue;
                streamed.append(event.delta);
                if (streamed.length() > MAX_RESPONSE_CHARS) {
                    throw new IllegalStateException("Coach K response was too large.");
                }
                if (onDelta != null && ok) onDelta.accept(event.delta);
            } else if (event.isError()) {
                if (ok) {
                    throw new IllegalStateException(messageForStatus(
                            "incomplete_response".equals(event.error) ? 502 : 422));
                }
                // Error status: the status itself is the failure; the
                // caller throws it typed once the body is drained.
            } else if (event.isDone()) {
                streamed.setLength(0);
                streamed.append(event.doneReply);
                sawDone = true;
            }
        }
        return new StreamBody(response.toString(), streamed.toString(), sawDone);
    }

    /** The sibling token endpoint for a tutor endpoint: https://host/api/tutor -> https://host/api/token. */
    static String deriveTokenUrl(String endpoint) {
        if (endpoint == null) throw new IllegalArgumentException("Set your HTTPS Coach K endpoint in Profile first.");
        String trimmed = endpoint.trim();
        while (trimmed.endsWith("/")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        if (!trimmed.endsWith("/api/tutor")) {
            throw new IllegalArgumentException("Coach K endpoint must end in /api/tutor to mint an install token.");
        }
        return trimmed.substring(0, trimmed.length() - "/api/tutor".length()) + "/api/token";
    }

    /**
     * Mint a per-install token from the proxy that serves this endpoint
     * (POST {installId} to the sibling /api/token). The token is stored
     * encrypted by the caller. Any failure throws, and the caller proceeds
     * without an install token — minting must never block the legacy path.
     */
    static String mintInstallToken(String endpoint, String installId) throws Exception {
        URL url = new URL(deriveTokenUrl(endpoint));
        if (!"https".equalsIgnoreCase(url.getProtocol())) {
            throw new IllegalArgumentException("Coach K endpoint must use HTTPS.");
        }
        JSONObject body = new JSONObject().put("installId", installId);
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        // C-09: mint must not follow redirects either (installId in body).
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(MINT_READ_TIMEOUT_MS);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setFixedLengthStreamingMode(bytes.length);
        int status;
        String response;
        try {
            try (OutputStream output = connection.getOutputStream()) {
                output.write(bytes);
            }
            status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            response = readCapped(stream);
        } finally {
            connection.disconnect();
        }
        return mintedTokenFromResponse(response, status, installId);
    }

    /**
     * The minted token out of one /api/token response, validated against
     * the wire contract both proxies mint (api/install-token.js,
     * cloudflare/worker): {@code k1.<installId>.<expSeconds>.<hmacHex>}.
     * Pure, so the validation is unit-testable without a network. The old
     * check accepted any non-blank string and the caller stored it
     * encrypted: a broken/hostile endpoint could plant a huge or
     * CRLF-bearing value that then rode the Authorization header on every
     * ask (431/header errors are not 401, so the re-mint retry never
     * cleared it), or a token minted for a different install, silently
     * spending that install's quota and defeating per-install revoke.
     * An already-expired token is likewise malformed here: accepting it
     * only buys a guaranteed 401 plus the retry.
     */
    static String mintedTokenFromResponse(String response, int status, String installId) {
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("Could not mint a Coach K install token (HTTP " + status + ").");
        }
        JSONObject result;
        try {
            result = new JSONObject(response == null ? "" : response);
        } catch (org.json.JSONException e) {
            throw new IllegalStateException("Could not mint a Coach K install token (malformed response).");
        }
        Object token = result.opt("token");
        if (!(token instanceof String) || !isMintedTokenFor(((String) token).trim(), installId)) {
            throw new IllegalStateException("Could not mint a Coach K install token (malformed response).");
        }
        return ((String) token).trim();
    }

    /** True when {@code token} is a well-formed, unexpired k1 token minted
     *  for exactly this install id. Shape only — the HMAC is the server's
     *  to verify; this keeps poisoned values out of the secret store. */
    static boolean isMintedTokenFor(String token, String installId) {
        if (token == null || installId == null) return false;
        String[] parts = token.split("\\.", -1);
        if (parts.length != 4 || !"k1".equals(parts[0])) return false;
        if (!CoachInstallId.isValid(parts[1])
                || !parts[1].equalsIgnoreCase(installId.trim())) return false;
        if (parts[2].isEmpty() || parts[2].length() > 12) return false;
        long expSeconds = 0;
        for (int i = 0; i < parts[2].length(); i++) {
            char c = parts[2].charAt(i);
            if (c < '0' || c > '9') return false;
            expSeconds = expSeconds * 10 + (c - '0');
        }
        if (expSeconds * 1000L <= System.currentTimeMillis()) return false;
        if (parts[3].length() != 64) return false;
        for (int i = 0; i < parts[3].length(); i++) {
            char c = parts[3].charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F'))) {
                return false;
            }
        }
        return true;
    }
}
