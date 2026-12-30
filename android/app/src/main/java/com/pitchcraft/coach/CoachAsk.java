package com.pitchcraft.coach;

/**
 * Hook for asking the existing Coach K endpoint. The legacy forms send mode
 * "challenger" (MainActivity); {@link #askThread} carries the real mode so
 * the label a screen shows equals the mode sent. The reply callback runs on
 * the UI thread. Still a functional interface: callers that pass a
 * two-argument lambda keep working.
 */
interface CoachAsk {
    void ask(String question, java.util.function.Consumer<String> reply);

    /**
     * Additive contract (Trequo profile lane, Instinct, 2026-11-26). {@code onReply} receives a real reply only.
     * {@code onError} receives a failure message so a screen can keep its previous reply and offer a retry
     * that repeats the same captured question. Both callbacks run on the UI thread.
     * The default keeps legacy behaviour: it delegates to the two-argument form and never calls {@code onError},
     * because a legacy implementation folds failures into the reply text. An implementation that can tell
     * failure from a reply (MainActivity) overrides this method. Implemented, not compiled or run.
     */
    default void ask(String question, java.util.function.Consumer<String> onReply, java.util.function.Consumer<String> onError) {
        ask(question, onReply);
    }

    /**
     * Additive contract (audit item 4, 10 Dec 2026): streamed form of the
     * 3-argument ask. {@code onDelta} receives each text chunk as it
     * arrives, {@code onReply} the full reply at the end, {@code onError}
     * a failure message. The default keeps legacy behaviour: it delegates
     * to the 3-argument form and never calls {@code onDelta}, because a
     * legacy implementation only ever delivers a whole reply. An
     * implementation that can stream (MainActivity) overrides this method.
     * All callbacks run on the UI thread.
     */
    default void askStreaming(String question, java.util.function.Consumer<String> onDelta,
                              java.util.function.Consumer<String> onReply, java.util.function.Consumer<String> onError) {
        ask(question, onReply, onError);
    }

    /**
     * Thread form (12 Dec 2026): real {@code mode} (already normalised by
     * CoachKThreadStore.normalizeMode) plus prior [role, text] history,
     * streamed like {@link #askStreaming}. The default delegates to the
     * legacy streamed form — mode and history are dropped — so only an
     * implementation that really sends them (MainActivity) may claim the
     * mode-true label; screens must use this form for that label.
     */
    default void askThread(String mode, java.util.List<String[]> history, String question,
                           java.util.function.Consumer<String> onDelta,
                           java.util.function.Consumer<String> onReply,
                           java.util.function.Consumer<String> onError) {
        askStreaming(question, onDelta, onReply, onError);
    }
}
