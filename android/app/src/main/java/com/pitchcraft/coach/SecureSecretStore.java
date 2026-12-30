package com.pitchcraft.coach;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class SecureSecretStore implements ApiKeyStore.SecretBox {
    /** Serialises key creation and secret read/write across instances and
        threads: two concurrent first uses could both generate a key for
        the alias, and the second would orphan ciphertext written under
        the first. */
    private static final Object LOCK = new Object();
    private static final String KEY_ALIAS = "pitchcraft.credentials.v1";
    /** Secrets live in their own SharedPreferences file, excluded from Auto Backup and
        device transfer (backup_rules.xml, data_extraction_rules.xml) — FP-14. The blobs
        are device-bound (AndroidKeyStore), so a backed-up copy would be useless elsewhere. */
    private static final String SECRETS_FILE = "pitchcraft-secrets";
    private final SharedPreferences secrets;
    /** The legacy store, a read-only migration source: secrets written before FP-14 live
        as "secret.<name>" in the "pitchcraft" file. On first read they are copied to the
        new file and removed from the old one. */
    private final PitchCraftStore store;

    SecureSecretStore(Context context, PitchCraftStore store) {
        this.store = store;
        this.context = context.getApplicationContext();
        this.secrets = this.context.getSharedPreferences(SECRETS_FILE, Context.MODE_PRIVATE);
    }

    private final Context context;

    @Override
    public void put(String name, String value) throws Exception {
        synchronized (LOCK) { putLocked(name, value); }
    }

    @Override
    public void remove(String name) throws Exception {
        synchronized (LOCK) {
            // R-01: remove the entry itself, committed, plus any legacy
            // copy — an empty-string tombstone is not deletion.
            if (!secrets.edit().remove("secret." + name).commit()) {
                throw new java.io.IOException("Secret could not be deleted.");
            }
            store.remove("secret." + name);
        }
    }

    private void putLocked(String name, String value) throws Exception {
        if (value == null || value.isEmpty()) {
            if (!secrets.edit().remove("secret." + name).commit()) {
                throw new java.io.IOException("Secret could not be saved.");
            }
            store.remove("secret." + name);
            return;
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
        String encoded = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + ":"
                + Base64.encodeToString(encrypted, Base64.NO_WRAP);
        // commit before dropping the legacy copy: apply() on two different
        // prefs files has no cross-file ordering guarantee, so process
        // death could persist the legacy removal without the new copy.
        if (!secrets.edit().putString("secret." + name, encoded).commit()) {
            throw new java.io.IOException("Secret could not be saved.");
        }
        store.remove("secret." + name);
    }

    @Override
    public String get(String name) throws Exception {
        synchronized (LOCK) { return getLocked(name); }
    }

    private String getLocked(String name) throws Exception {
        String encoded = secrets.getString("secret." + name, "");
        if (encoded == null) encoded = "";
        if (encoded.isEmpty() && store.contains("secret." + name)) {
            // One-time migration (FP-14): a secret written before the move lives in the
            // legacy "pitchcraft" file. Copy the encrypted blob across and drop the old copy.
            encoded = store.get("secret." + name, "");
            if (encoded == null) encoded = "";
            // Only drop the legacy copy once the migrated copy is on disk.
            if (secrets.edit().putString("secret." + name, encoded).commit()) {
                store.remove("secret." + name);
            }
        }
        if (encoded.isEmpty()) return "";
        String[] parts = encoded.split(":", 2);
        if (parts.length != 2) throw new IllegalStateException("Stored credential is invalid; enter it again.");
        byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
        byte[] ciphertext = Base64.decode(parts[1], Base64.NO_WRAP);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }

    private SecretKey key() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}
