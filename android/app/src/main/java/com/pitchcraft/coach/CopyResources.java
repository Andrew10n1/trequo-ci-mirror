package com.pitchcraft.coach;

import android.content.Context;

/**
 * Resource form of a copy-table entry (lint burndown 2026-12-26).
 * Count-bearing entries are {@code <plurals>} resources, so the
 * Context overloads in the *Copy classes cannot call getString on
 * them. This resolves plain strings with getString and plurals with
 * getQuantityString, taking the quantity from the format argument
 * that governs the noun (first numeric argument unless the caller
 * names another position: e.g. calibration bins are argument 4).
 * The EN/DE tables remain the pure-logic runtime source; the XML
 * mirrors carry the same one/other forms for resource consumers.
 */
final class CopyResources {

    private CopyResources() { }

    static String get(Context context, int resId, Object... args) {
        return get(context, resId, -1, args);
    }

    static String get(Context context, int resId, int quantityArg, Object... args) {
        if (!"plurals".equals(context.getResources().getResourceTypeName(resId))) {
            return context.getString(resId, args);
        }
        int quantity = 2;
        if (quantityArg >= 0 && quantityArg < args.length
                && args[quantityArg] instanceof Number) {
            quantity = ((Number) args[quantityArg]).intValue();
        } else {
            for (Object arg : args) {
                if (arg instanceof Number) {
                    quantity = ((Number) arg).intValue();
                    break;
                }
            }
        }
        return context.getResources().getQuantityString(resId, quantity, args);
    }
}
