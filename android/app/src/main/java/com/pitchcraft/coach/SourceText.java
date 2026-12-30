package com.pitchcraft.coach;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain text from a fetched page, and the exact-quote check that decides source verification.
 * Pure logic, no Android. A quote is verified only when it appears verbatim in the page text, after
 * whitespace is collapsed on both sides. Paraphrase never verifies: a claim must quote its source.
 */
final class SourceText {
    /** A quote shorter than this is too generic to prove anything (a single phrase, a name). */
    static final int MIN_QUOTE_CHARS = 20;

    private static final Pattern SCRIPT_STYLE = Pattern.compile(
            "(?is)<(script|style|noscript)[^>]*>.*?</\\1\\s*>");
    private static final Pattern TAG = Pattern.compile("(?s)<[^>]+>");
    private static final Pattern SPACE = Pattern.compile("\\s+");

    private SourceText() {
    }

    /** Visible text of an HTML page: scripts and styles dropped, tags removed, common entities decoded. */
    static String fromHtml(String html) {
        if (html == null) return "";
        String s = SCRIPT_STYLE.matcher(html).replaceAll(" ");
        s = TAG.matcher(s).replaceAll(" ");
        s = s.replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&amp;", "&");
        return collapse(s);
    }

    /** Whitespace collapsed to single spaces and trimmed. */
    static String collapse(String s) {
        if (s == null) return "";
        Matcher m = SPACE.matcher(s);
        return m.replaceAll(" ").trim();
    }

    /** True when the quote is long enough and appears verbatim in the text (whitespace-collapsed). */
    static boolean containsQuote(String text, String quote) {
        String q = collapse(quote);
        if (q.length() < MIN_QUOTE_CHARS) return false;
        return collapse(text).contains(q);
    }
}
