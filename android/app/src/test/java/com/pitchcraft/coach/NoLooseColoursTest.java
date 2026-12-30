package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/**
 * Design-system guard (16 Dec 2026, extended 26 Dec 2026): colour literals
 * live only in the token files. Covers any-alpha {@code 0xAARRGGBB} literals
 * and literal {@code Color.rgb/argb} tuples, recursively, so alpha scrims
 * and scene tuples cannot drift loose again. Computed colours (channels from
 * a token or data) are fine; hash constants and view tag ids are exempt by
 * exact file+value below, never by pattern.
 */
public class NoLooseColoursTest {
    private static final Set<String> TOKEN_FILES = new HashSet<>(Arrays.asList(
            "PremiumUi.java", "CraftGate.java", "TrequoWorld.java", "AccentPalette.java", "SceneTokens.java",
            // TrequoTokens is the single source of truth for design tokens (exhibit palette, train 13).
            "TrequoTokens.java",
            // Flat lesson illustrations: original artwork palettes (round-5 Learn), not UI chrome.
            "FlatSceneView.java", "LearnSceneCard.java"));
    /** Non-colour 8-hex constants: hash seeds and view tag ids. */
    private static final Set<String> NON_COLOUR = new HashSet<>(Arrays.asList(
            "ChalkUi.java:0x5DEECE66",
            "MatchReviewEngine.java:0x811C9DC5",
            "MatchReviewEngine.java:0x01000193",
            "MockUi.java:0x7F0B7C01",
            "TrequoUi.java:0x7F0B7C02",
            "TrequoUi.java:0x7F0B7C03",
            "TrequoUi.java:0x7F0B7C04"));
    private static final Pattern LITERAL = Pattern.compile("0x[0-9A-Fa-f]{8}\\b");
    private static final Pattern TUPLE = Pattern.compile(
            "Color\\.(?:rgb|argb)\\(\\d+,\\s*\\d+,\\s*\\d+(?:,\\s*\\d+)?\\)");

    @Test
    public void colourLiteralsStayInTokenFiles() throws Exception {
        File dir = new File("src/main/java/com/pitchcraft/coach");
        List<File> files = new ArrayList<>();
        collect(dir, files);
        assertTrue("source dir found: " + dir.getAbsolutePath(), files.size() > 100);
        List<String> offenders = new ArrayList<>();
        for (File f : files) {
            if (TOKEN_FILES.contains(f.getName())) continue;
            int line = 0;
            for (String text : Files.readAllLines(f.toPath())) {
                line++;
                String code = text.replaceAll("//.*", "");
                if (code.trim().startsWith("*") || code.trim().startsWith("/*")) continue;
                Matcher m = LITERAL.matcher(code);
                while (m.find()) {
                    String key = f.getName() + ":" + m.group().toUpperCase().replace("0X", "0x");
                    if (NON_COLOUR.contains(key)) continue;
                    offenders.add(f.getName() + ":" + line + " " + m.group());
                }
                Matcher t = TUPLE.matcher(code);
                while (t.find()) {
                    offenders.add(f.getName() + ":" + line + " " + t.group());
                }
            }
        }
        assertTrue("loose colour literals: " + offenders, offenders.isEmpty());
    }

    private static void collect(File dir, List<File> out) {
        File[] entries = dir.listFiles();
        if (entries == null) return;
        for (File e : entries) {
            if (e.isDirectory()) collect(e, out);
            else if (e.getName().endsWith(".java")) out.add(e);
        }
    }
}
