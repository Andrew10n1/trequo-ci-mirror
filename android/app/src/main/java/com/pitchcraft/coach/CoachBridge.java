package com.pitchcraft.coach;


/**
 * Coach K network bridge (MainActivity split, 16 Dec 2026): builds the {@link CoachAsk} that the Decision Trainer,
 * Match Review and Coach K screens call, runs it on the shared worker, mints and refreshes the per-install token and
 * returns replies on the UI thread. No view code here.
 */
final class CoachBridge {
    private final MainActivity a;

    CoachBridge(MainActivity activity) {
        this.a = activity;
    }

    /** Coach K hook for the Decision Trainer and Match Review screens (existing endpoint, mode "challenger").
     * The challenge carries the learner's context (current lesson, mastery, revisit list — see
     * ProfileHub.buildCoachContext, as ProfileHub.callCoach does), so Coach K challenges this learner,
     * not a generic one. */
    CoachAsk coachAsk() {
        return new CoachAsk() {
            @Override
            public void ask(String question, java.util.function.Consumer<String> reply) {
                // Legacy form: a failure is folded into the reply text, as before.
                ask(question, reply, message -> reply.accept(a.getString(R.string.coach_unavailable, message)));
            }

            @Override
            public void ask(String question, java.util.function.Consumer<String> onReply, java.util.function.Consumer<String> onError) {
                CoachRetryGate gate = new CoachRetryGate();
                execute(() -> {
                    String out = null;
                    String failure = null;
                    try {
                        String endpoint = a.store.get("coach.endpoint", "");
                        String installId = CoachInstallId.getOrCreate(new StoreKeyValue(a.store));
                        out = askWithFreshToken(endpoint, installId, question, gate);
                    } catch (Exception e) {
                        failure = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    }
                    final String shown = out;
                    final String error = failure;
                    deliver(gate, onReply, onError, shown, error);
                });
            }

            @Override
            public void askStreaming(String question, java.util.function.Consumer<String> onDelta, java.util.function.Consumer<String> onReply, java.util.function.Consumer<String> onError) {
                CoachRetryGate gate = new CoachRetryGate();
                execute(() -> {
                    String out = null;
                    String failure = null;
                    try {
                        String endpoint = a.store.get("coach.endpoint", "");
                        String installId = CoachInstallId.getOrCreate(new StoreKeyValue(a.store));
                        out = askStreamedWithFreshToken(endpoint, installId, question, onDelta, gate);
                    } catch (Exception e) {
                        failure = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    }
                    final String shown = out;
                    final String error = failure;
                    deliver(gate, onReply, onError, shown, error);
                });
            }

            @Override
            public void askThread(String mode, java.util.List<String[]> history, String question,
                                  java.util.function.Consumer<String> onDelta,
                                  java.util.function.Consumer<String> onReply,
                                  java.util.function.Consumer<String> onError) {
                // Mode-true (12 Dec 2026): the normalised mode the screen
                // labels is the mode sent; thread history rides along.
                // "What Coach K remembers" joins the context ONLY under the
                // existing share-notes consent (coach.share.v3).
                final String sentMode = CoachKThreadStore.normalizeMode(mode);
                CoachRetryGate gate = new CoachRetryGate();
                execute(() -> {
                    String out = null;
                    String failure = null;
                    try {
                        String endpoint = a.store.get("coach.endpoint", "");
                        String installId = CoachInstallId.getOrCreate(new StoreKeyValue(a.store));
                        String context = a.profile.buildCoachContext();
                        if ("1".equals(a.store.get(ProfileHub.COACH_SHARE_KEY, "0"))) {
                            context += new CoachKThreadStore(new StoreKeyValue(a.store)).memoryContext();
                        }
                        out = askStreamedWithFreshToken(endpoint, installId, sentMode, context, history, question, onDelta, gate);
                    } catch (Exception e) {
                        failure = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    }
                    final String shown = out;
                    final String error = failure;
                    deliver(gate, onReply, onError, shown, error);
                });
            }
        };
    }

    /**
     * One streamed Coach K call with a per-install token (audit item 4).
     * A 401 means the stored install token expired (90 days) or the saved
     * legacy token was rejected: drop the stored install token, mint a
     * fresh one, and retry once. A mint failure is not fatal — the call
     * proceeds with the legacy token (or none), exactly as before.
     */
    private String askStreamedWithFreshToken(String endpoint, String installId, String question,
                                             java.util.function.Consumer<String> onDelta,
                                             CoachRetryGate gate) throws Exception {
        // Legacy callers (Decision Trainer, Match Review) label themselves
        // challenger, and challenger is what is sent.
        return askStreamedWithFreshToken(endpoint, installId, "challenger",
                a.profile.buildCoachContext(), null, question, onDelta, gate);
    }

    private String askStreamedWithFreshToken(String endpoint, String installId, String mode, String context,
                                             java.util.List<String[]> history, String question,
                                             java.util.function.Consumer<String> onDelta,
                                             CoachRetryGate gate) throws Exception {
        java.util.function.Consumer<String> uiDelta = delta -> {
            if (onDelta == null || delta == null) return;
            // Record before posting: a received delta will be shown, so a
            // later retry must fail closed instead of duplicating it.
            gate.noteDeltaDelivered(delta);
            a.runOnUiThread(() -> {
                if (!a.isFinishing() && !a.isDestroyed()) onDelta.accept(delta);
            });
        };
        try {
            return CoachApi.askStreamed(endpoint, a.secrets.get("coach.token"), ensureInstallToken(endpoint, installId),
                    installId, mode, context, question, uiDelta, history, gate.idempotencyKey());
        } catch (Exception e) {
            // Typed status only (bugscan lane 2): server error text that
            // merely mentions "HTTP 401" must not clear/re-mint/retry, and
            // the gate refuses a retry that would duplicate streamed text
            // or run twice. Same idempotency key on the retry.
            if (!isInstallTokenRejected(e) || !gate.tryBeginRetry()) throw e;
            clearStoredInstallToken();
            return CoachApi.askStreamed(endpoint, a.secrets.get("coach.token"), ensureInstallToken(endpoint, installId),
                    installId, mode, context, question, uiDelta, history, gate.idempotencyKey());
        }
    }

    /**
     * Non-streamed Coach K call with the same 90-day re-mint as the streamed path:
     * a 401 drops the stored install token, mints a fresh one and retries once.
     */
    private String askWithFreshToken(String endpoint, String installId, String question,
                                     CoachRetryGate gate) throws Exception {
        return askWithFreshToken(endpoint, installId, "challenger",
                a.profile.buildCoachContext(), question, gate);
    }

    private String askWithFreshToken(String endpoint, String installId, String mode, String context,
                                     String question, CoachRetryGate gate) throws Exception {
        try {
            return CoachApi.ask(endpoint, a.secrets.get("coach.token"), ensureInstallToken(endpoint, installId),
                    installId, mode, context, question, null, gate.idempotencyKey());
        } catch (Exception e) {
            if (!isInstallTokenRejected(e) || !gate.tryBeginRetry()) throw e;
            clearStoredInstallToken();
            return CoachApi.ask(endpoint, a.secrets.get("coach.token"), ensureInstallToken(endpoint, installId),
                    installId, mode, context, question, null, gate.idempotencyKey());
        }
    }

    /**
     * Synchronous mode-true ask for callers already on a worker thread
     * (Profile/Learn/Create via ProfileCoachSection). Same per-install
     * token, install id, idempotency key and single 401 re-mint retry as
     * the Coach K screens; the legacy 5-arg CoachApi.ask sent only the
     * shared token, so an install-token-only setup 401'd from Profile
     * while Coach K screens worked (slice A audit, 2026-12-25).
     */
    String askMode(String mode, String context, String question) throws Exception {
        String endpoint = a.store.get("coach.endpoint", "");
        String installId = CoachInstallId.getOrCreate(new StoreKeyValue(a.store));
        return askWithFreshToken(endpoint, installId, mode, context, question, new CoachRetryGate());
    }

    /**
     * Queue work without crashing when the activity is already destroyed
     * (onDestroy shutdownNow()s the worker, so execute() can throw
     * RejectedExecutionException on a late tap / queued callback).
     */
    private void execute(Runnable work) {
        // Guard lives in MainActivity.submitCoach now (audit C-04/C-12):
        // Coach K runs on its own single-thread queue, never the parse queue.
        a.submitCoach(work);
    }

    /**
     * Deliver on the UI thread only while the activity is alive.
     * runOnUiThread on a destroyed activity still runs the runnable, so
     * without this guard a late reply repainted a dead view tree and kept
     * it reachable until the network call finished.
     */
    private void deliver(CoachRetryGate gate,
                         java.util.function.Consumer<String> onReply,
                         java.util.function.Consumer<String> onError,
                         String shown, String error) {
        if (!gate.tryDeliverFinal()) return; // exactly one final delivery per ask
        a.runOnUiThread(() -> {
            if (a.isFinishing() || a.isDestroyed()) return;
            if (error != null) {
                if (onError != null) onError.accept(error);
            } else if (onReply != null) {
                onReply.accept(shown);
            }
        });
    }

    /**
     * True only for a real HTTP 401 from the tutor endpoint (typed status,
     * bugscan lane 2). Server-supplied error text mentioning 401 on another
     * status does not qualify.
     */
    static boolean isInstallTokenRejected(Exception e) {
        return e instanceof CoachApi.HttpStatusException
                && ((CoachApi.HttpStatusException) e).status == 401;
    }

    /**
     * Legacy message classifier, kept for existing tests/diagnostics. Not
     * used for retry decisions — see {@link #isInstallTokenRejected(Exception)}.
     */
    static boolean isInstallTokenRejected(String message) {
        return message != null && message.contains("HTTP 401");
    }

    private void clearStoredInstallToken() {
        try {
            a.secrets.put("coach.install_token", "");
        } catch (Exception ignored) {
            // An unreadable store cannot be cleared; minting still retries with a fresh token.
        }
    }

    /**
     * Per-install token, minted once and stored encrypted under
     * {@code coach.install_token}. A mint failure returns "" so the call
     * proceeds with the legacy token (or none): minting must never block
     * Coach K for an install whose proxy has no token secret configured.
     */
    private String ensureInstallToken(String endpoint, String installId) {
        try {
            String existing = a.secrets.get("coach.install_token");
            if (existing != null && !existing.trim().isEmpty()) return existing.trim();
        } catch (Exception ignored) {
            // An unreadable stored token is treated as absent; mint a fresh one below.
        }
        try {
            String minted = CoachApi.mintInstallToken(endpoint, installId);
            try {
                a.secrets.put("coach.install_token", minted);
            } catch (Exception ignored) {
                // The minted token is still used for this call; it just is not kept.
            }
            return minted;
        } catch (Exception ignored) {
            return "";
        }
    }
}
