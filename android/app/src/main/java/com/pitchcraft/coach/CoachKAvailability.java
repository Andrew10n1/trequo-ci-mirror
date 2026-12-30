package com.pitchcraft.coach;

import java.util.Locale;

/**
 * The Coach K availability state (audit item 4, 10 Dec 2026): one clear
 * sentence for each way Coach K can be unreachable, instead of one
 * generic "did not answer" for all of them.
 *
 * <p>Classification is message-based on purpose. {@link CoachApi} throws
 * {@link IllegalStateException} with stable, unit-pinned texts, and the
 * network failures arrive as {@link java.io.IOException} subtypes; the
 * classifier maps those to states without changing any throwing code.
 * A state the classifier does not recognise degrades to UNAVAILABLE —
 * never to a fake reply, and never to silence.
 *
 * <p>Pure Java, no Android classes; covered by a plain JUnit test.
 */
final class CoachKAvailability {
    enum State {
        READY,
        NOT_CONFIGURED,
        OFFLINE,
        AUTH,
        RATE_LIMITED,
        UNAVAILABLE,
        BLOCKED,
        TOO_LONG
    }

    private CoachKAvailability() {}

    /** Classify a thrown failure. Connectivity failures (no HTTP status at all) are OFFLINE. */
    static State classify(Exception e) {
        if (e == null) return State.UNAVAILABLE;
        if (e instanceof java.net.UnknownHostException
                || e instanceof java.net.ConnectException
                || e instanceof java.net.SocketTimeoutException
                || e instanceof java.net.SocketException) {
            return State.OFFLINE;
        }
        if (e instanceof java.io.IOException) return State.OFFLINE;
        return classifyMessage(e.getMessage());
    }

    /** Classify a failure message (the form ReviewUi.askCoach receives). */
    static State classifyMessage(String message) {
        String text = message == null ? "" : message;
        if (text.contains("Set your HTTPS Coach K endpoint")) return State.NOT_CONFIGURED;
        if (text.contains("rejected the access token") || text.contains("HTTP 401")) return State.AUTH;
        if (text.contains("Too many Coach K requests")) return State.RATE_LIMITED;
        if (text.contains("too long for Coach K")) return State.TOO_LONG;
        if (text.contains("can't answer that request")) return State.BLOCKED;
        if (text.contains("temporarily unavailable")
                || text.contains("could not finish a usable answer")
                || text.contains("malformed response")
                || text.contains("request failed (HTTP")) return State.UNAVAILABLE;
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("unable to resolve host")
                || lower.contains("failed to connect")
                || lower.contains("connection refused")
                || lower.contains("timed out")
                || lower.contains("network is unreachable")
                || lower.contains("no route to host")) return State.OFFLINE;
        return State.UNAVAILABLE;
    }

    /** Short title for the state, used in the error card and the column status line. */
    static String title(State state) {
        return title(state, false);
    }

    /** Title in the app language (EN default, DE when chosen in Settings).
     *  CHECKED_PERSONAL_USE German, du-form. */
    static String title(State state, boolean german) {
        if (german) {
            switch (state) {
                case READY: return "Coach K ist bereit";
                case NOT_CONFIGURED: return "Coach K ist nicht eingerichtet";
                case OFFLINE: return "Coach K ist nicht erreichbar";
                case AUTH: return "Coach K hat das gespeicherte Token abgelehnt";
                case RATE_LIMITED: return "Coach K ist gerade beschäftigt";
                case BLOCKED: return "Coach K kann das nicht beantworten";
                case TOO_LONG: return "Diese Nachricht ist zu lang für Coach K";
                case UNAVAILABLE:
                default: return "Coach K hat nicht geantwortet";
            }
        }
        switch (state) {
            case READY: return "Coach K is ready";
            case NOT_CONFIGURED: return "Coach K is not set up";
            case OFFLINE: return "Coach K can't be reached";
            case AUTH: return "Coach K rejected the saved token";
            case RATE_LIMITED: return "Coach K is busy";
            case BLOCKED: return "Coach K can't answer that";
            case TOO_LONG: return "That message is too long for Coach K";
            case UNAVAILABLE:
            default: return "Coach K did not answer";
        }
    }

    /** Plain-words explanation for the state. It never carries provider or error details. */
    static String message(State state) {
        return message(state, false);
    }

    /** Explanation in the app language. The German offline text keeps the
     *  same honesty as the English one: the message may already have
     *  reached the service, so it never claims nothing was sent. */
    static String message(State state, boolean german) {
        if (german) {
            switch (state) {
                case READY: return "Frag nach dem Moment, der vor dir liegt.";
                case NOT_CONFIGURED: return "Füge den Coach-K-Endpunkt im Profil hinzu, um das zu nutzen. Deine Auswertung und deine Antworten brauchen ihn nicht.";
                case OFFLINE: return "Von Coach K kam keine Antwort zurück. Prüfe deine Verbindung und sende dann erneut — deine Nachricht hat den Dienst möglicherweise nicht erreicht.";
                case AUTH: return "Prüfe das Token im Profil unter den Coach-K-Einstellungen oder lösche es, damit die App ein neues Installations-Token erstellt.";
                case RATE_LIMITED: return "Zu viele Coach-K-Anfragen. Warte eine Minute und versuche es erneut.";
                case BLOCKED: return "Formuliere es anders und versuche es erneut.";
                case TOO_LONG: return "Kürze sie und versuche es erneut.";
                case UNAVAILABLE:
                default: return "Der Dienst ist vorübergehend nicht verfügbar. Versuche es gleich noch einmal.";
            }
        }
        switch (state) {
            case READY: return "Ask about the moment in front of you.";
            case NOT_CONFIGURED: return "Add the Coach K endpoint in Profile to use this. Your review and answers do not need it.";
            case OFFLINE: return "No answer came back from Coach K. Check your connection, then try sending again — your message may not have reached the service.";
            case AUTH: return "Check the token in Profile › Coach K settings, or clear it so the app mints a fresh install token.";
            case RATE_LIMITED: return "Too many Coach K requests. Wait a minute and try again.";
            case BLOCKED: return "Rephrase it and try again.";
            case TOO_LONG: return "Shorten it and try again.";
            case UNAVAILABLE:
            default: return "The service is temporarily unavailable. Try again in a moment.";
        }
    }
}
