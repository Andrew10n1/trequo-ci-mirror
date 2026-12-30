package com.pitchcraft.coach;

import java.util.UUID;

/**
 * Stable per-install identity for Coach K (audit item 4, 10 Dec 2026).
 *
 * <p>The old design authenticated every install with one shared bearer
 * token: revoking it broke all installs at once, and one install could
 * spend the whole proxy budget. A per-install token is minted for one
 * install id (see api/install-token.js and api/token.js), carries its own
 * quota, and can be revoked by install id.
 *
 * <p>The id is a random UUID generated once and stored under
 * {@code coach.install_id}. It identifies an install, not a person: it
 * carries no account data, and clearing the app's Coach K settings mints
 * a fresh one. It is stored in the plain app store, not the encrypted
 * secret store — it is an identifier, not a credential; the minted token
 * itself lives encrypted under {@code coach.install_token}.
 *
 * <p>Pure Java, no Android classes; covered by a plain JUnit test.
 */
final class CoachInstallId {
    static final String KEY = "coach.install_id";

    private CoachInstallId() {}

    /** Return the stored install id, generating and storing one first when there is none. */
    static String getOrCreate(KeyValueStore store) {
        String stored = store == null ? "" : store.get(KEY, "");
        if (stored != null && isValid(stored.trim())) return stored.trim();
        String fresh = UUID.randomUUID().toString();
        if (store != null) store.put(KEY, fresh);
        return fresh;
    }

    /** True when the value is a canonical UUID (8-4-4-4-12 hex, any case) —
     *  the same shape the server enforces (api/install-token.js). Deliberately
     *  not UUID.fromString(): that accepts short groups (an 11-digit last
     *  group decodes fine), which the server would then refuse at mint time. */
    static boolean isValid(String value) {
        if (value == null) return false;
        String trimmed = value.trim();
        if (trimmed.length() != 36) return false;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (i == 8 || i == 13 || i == 18 || i == 23) {
                if (c != '-') return false;
            } else if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F'))) {
                return false;
            }
        }
        return true;
    }
}
