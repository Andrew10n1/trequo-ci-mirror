package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Shared EN/DE resource harness (lint burndown 2026-12-26).
 * Count-bearing copy is {@code <plurals>} now, so key-set checks
 * must count R.string and R.plurals together, and table/resource
 * drift checks must compare a table entry against the plural form
 * it mirrors (one-entry against quantity 1, many/other entry
 * against quantity 2, with the DE entry required to match the
 * same form). Merged one/many pairs share one plurals id, so
 * completeness is distinct RES ids == resource keys.
 */
final class GermanCopyAssert {

    private GermanCopyAssert() { }

    /** Every prefixed key exists in DE, non-empty, and differs from EN. */
    static int countKeys(Context en, Context de, String prefix,
                         String... identicalByLanguage) throws Exception {
        Set<String> identical = new HashSet<>(Arrays.asList(identicalByLanguage));
        int checked = 0;
        for (Field field : R.string.class.getFields()) {
            if (!field.getName().startsWith(prefix)) continue;
            int id = field.getInt(null);
            String english = en.getString(id);
            String german = de.getString(id);
            assertFalse(field.getName(), german.trim().isEmpty());
            if (!identical.contains(field.getName())) {
                assertFalse(field.getName() + " still English", german.equals(english));
            }
            checked++;
        }
        for (Field field : R.plurals.class.getFields()) {
            if (!field.getName().startsWith(prefix)) continue;
            int id = field.getInt(null);
            for (int quantity : new int[] {1, 2}) {
                String english = en.getResources().getQuantityString(id, quantity);
                String german = de.getResources().getQuantityString(id, quantity);
                assertFalse(field.getName() + " q" + quantity, german.trim().isEmpty());
                if (!identical.contains(field.getName())) {
                    assertFalse(field.getName() + " q" + quantity + " still English",
                            german.equals(english));
                }
            }
            checked++;
        }
        return checked;
    }

    /** Key set complete + EN/DE tables mirror resources entry for entry. */
    static void assertTablesMatch(Context en, Context de, String prefix, int minKeys,
                                  String[] enTable, String[] deTable, int[] res,
                                  String... identicalByLanguage) throws Exception {
        int checked = countKeys(en, de, prefix, identicalByLanguage);
        assertTrue("expected the full key set, checked " + checked, checked >= minKeys);
        assertEquals(enTable.length, deTable.length);
        assertEquals(enTable.length, res.length);
        Set<Integer> distinct = new HashSet<>();
        for (int id : res) distinct.add(id);
        assertEquals("distinct RES ids vs resource keys", checked, distinct.size());
        for (int i = 0; i < res.length; i++) {
            int id = res[i];
            if ("plurals".equals(en.getResources().getResourceTypeName(id))) {
                String enOne = en.getResources().getQuantityString(id, 1);
                String enOther = en.getResources().getQuantityString(id, 2);
                String deOne = de.getResources().getQuantityString(id, 1);
                String deOther = de.getResources().getQuantityString(id, 2);
                if (enTable[i].equals(enOne) && !enTable[i].equals(enOther)) {
                    assertEquals("DE one-form drift at " + i, deOne, deTable[i]);
                } else if (enTable[i].equals(enOther)) {
                    assertEquals("DE other-form drift at " + i, deOther, deTable[i]);
                } else {
                    fail("EN table/resource drift at " + i + ": table=<" + enTable[i]
                            + "> one=<" + enOne + "> other=<" + enOther + ">");
                }
            } else {
                assertEquals("EN table/resource drift at " + i, enTable[i], en.getString(id));
                assertEquals("DE table/resource drift at " + i, deTable[i], de.getString(id));
            }
            if (!Arrays.asList(identicalByLanguage)
                    .contains(en.getResources().getResourceEntryName(id))) {
                assertFalse("DE equals EN at " + i, deTable[i].equals(enTable[i]));
            }
        }
    }
}
