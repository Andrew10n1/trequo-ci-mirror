package com.pitchcraft.coach;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

/**
 * Persists unsaved EditText input in PitchCraftStore under "draft.<fieldId>" so drafts survive
 * activity recreation, and clears the key once the real save/start/complete action succeeds.
 */
final class DraftField {
    static final String PREFIX = "draft.";

    private DraftField() { }

    static String key(String fieldId) {
        return PREFIX + fieldId;
    }

    static void attach(PitchCraftStore store, EditText field, String fieldId) {
        if (store == null || field == null || fieldId == null || fieldId.isEmpty()) return;
        final String storeKey = key(fieldId);
        String saved = store.get(storeKey, "");
        if (!saved.isEmpty()) {
            field.setText(saved);
            field.setSelection(field.getText().length());
        }
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                store.put(storeKey, s == null ? "" : s.toString());
            }
        });
    }

    static void clear(PitchCraftStore store, String fieldId) {
        if (store == null || fieldId == null || fieldId.isEmpty()) return;
        store.put(key(fieldId), "");
    }
}
