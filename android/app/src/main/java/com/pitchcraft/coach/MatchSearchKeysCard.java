package com.pitchcraft.coach;

import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Settings card for the per-user match-search API keys (audit C-01, R-01,
 * R-02). Keys are masked, saved through ApiKeyStore into SecureSecretStore,
 * never shown back, logged, backed up or synced. Deletion is an explicit
 * Remove button per saved key: the fields start empty, so treating an
 * empty field as "delete" would wipe every key on any Save press.
 * The search proxy (api/match-search-proxy.js) is wired in
 * MatchSearchActivity via MatchSearchProxy; its bearer token is
 * secret-stored like the provider keys.
 */
final class MatchSearchKeysCard {
    private MatchSearchKeysCard() {}

    private interface Setter { boolean set(String value); }
    private interface Clearer { boolean clear(); }

    static LinearLayout render(MainActivity main, Runnable onChanged) {
        // One-piece with the Settings detail pages: hairline section
        // on the ground, quiet sentence-case label, no card fill.
        LinearLayout card = TrequoUi.card(main, TrequoUi.CardSize.SECTION);
        card.addView(TrequoA11y.heading(
                PremiumUi.mastheadKicker(main, "Match search keys")));
        card.addView(TrequoUi.text(main,
                "Optional free keys for searching real matches. They stay on this "
                        + "device in encrypted storage and are left out of backups and sync. "
                        + "Type a new key to replace a saved one, or use its Remove button "
                        + "to delete it. Leaving a field empty changes nothing.",
                13, TrequoTheme.TEXT_MUTED, false));
        ApiKeyStore keys = new ApiKeyStore(new StoreKeyValue(main.store),
                new SecureSecretStore(main, main.store));
        TextView status = TrequoUi.text(main, "", 13, TrequoTheme.TEXT_MUTED, false);
        EditText apiFootball = masked(main, "API-Football key", keys.hasApiFootballKey());
        EditText footballData = masked(main, "football-data.org key", keys.hasFootballDataKey());
        EditText youtube = masked(main, "YouTube Data API key", keys.hasYoutubeKey());
        EditText proxy = main.edit("Search proxy URL (optional, https://…)");
        proxy.setText(keys.proxyUrl());
        proxy.setSingleLine(true);
        EditText proxyToken = masked(main, "Search proxy token", keys.hasProxyToken());
        card.addView(apiFootball);
        addRemove(card, main, "Remove API-Football key", keys.hasApiFootballKey(),
                keys::clearApiFootballKey, status, onChanged);
        card.addView(footballData);
        addRemove(card, main, "Remove football-data.org key", keys.hasFootballDataKey(),
                keys::clearFootballDataKey, status, onChanged);
        card.addView(youtube);
        addRemove(card, main, "Remove YouTube key", keys.hasYoutubeKey(),
                keys::clearYoutubeKey, status, onChanged);
        card.addView(proxy);
        card.addView(proxyToken);
        addRemove(card, main, "Remove proxy token", keys.hasProxyToken(),
                keys::clearProxyToken, status, onChanged);
        card.addView(status);
        card.addView(TrequoUi.secondaryButton(main, "Save match search keys", () -> {
            save(apiFootball, keys::setApiFootballKey);
            save(footballData, keys::setFootballDataKey);
            save(youtube, keys::setYoutubeKey);
            save(proxyToken, keys::setProxyToken);
            boolean proxyOk = keys.setProxyUrl(proxy.getText().toString());
            status.setText(proxyOk ? R.string.lint_a_saved : R.string.lint_a_keys_proxy_not_saved);
            onChanged.run();
        }));
        return card;
    }

    private static void addRemove(LinearLayout card, MainActivity main, String label,
            boolean saved, Clearer clearer, TextView status, Runnable onChanged) {
        if (!saved) return;
        card.addView(TrequoUi.secondaryButton(main, label, () -> {
            boolean ok = clearer.clear();
            status.setText(ok ? main.getString(R.string.lint_a_keys_deleted, label) : main.getString(R.string.lint_a_keys_delete_failed, label));
            onChanged.run();
        }));
    }

    private static EditText masked(MainActivity main, String hint, boolean saved) {
        EditText field = main.edit(saved ? hint + " (saved — type to replace)" : hint);
        field.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setSingleLine(true);
        field.setContentDescription(hint);
        return field;
    }

    private static void save(EditText field, Setter setter) {
        String value = field.getText().toString().trim();
        if (!value.isEmpty()) setter.set(value);
    }
}
