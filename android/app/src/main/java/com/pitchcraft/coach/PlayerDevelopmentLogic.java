package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/* Player development and welfare: pure logic, no Android types (Instinct, 2026-11-25).
   Mirrors js/player-development.js. The input filter is a reminder, not privacy protection.
   The load check only restates AAP 2016 (via AAP News summary) time-off points and an IOC 2015
   overuse question. It gives no limits and no medical clearance. */
final class PlayerDevelopmentLogic {
    private PlayerDevelopmentLogic() {}

    static final String[] AGE_IDS = {"u8", "u10", "u12", "u14", "u16", "u18"};
    static final String[] AGE_LABELS = {"Under 8", "Under 10", "Under 12", "Under 14", "Under 16", "Under 18 and older"};

    static final String[] AREA_IDS = {"technical", "tactical", "physical", "psychosocial"};
    static final String[] AREA_LABELS = {"Technical", "Tactical", "Physical", "Mindset and team"};

    static final String SHARE_WARNING = "Your notes about players leave this phone only through the share action you choose next. "
        + "Free-text notes can still be sensitive even with aliases. Share only with people who should see them, and not over insecure channels.";

    static final String[] LIMITS = {
        "Offering performance supplements to young players is not appropriate (IOC 2015). Leave nutrition and supplement advice to qualified professionals and parents.",
        "Medical or health concerns (pain, injury, illness, eating, mood) are not for the coach to diagnose. Tell the player's parents or guardians and refer to a health professional.",
        "Safeguarding concerns are different. Follow your club or federation's reporting procedure and report to the person it names. Child protection concerns go to specialist services under national rules (FIFA Guardians programme page). Involve parents only where that guidance says it is appropriate, and never tell a person who may be involved in the concern. If a child may be in immediate danger, use your local emergency number (coach judgement).",
        "Do not store health details, diagnoses, photos, birth dates, school info or full names in this app."
    };

    static final String[] SAFEGUARDING_IDS = {"policy", "contact", "report", "training", "twoadults", "head", "pressure"};
    static final String[] SAFEGUARDING_QUESTIONS = {
        "I have read my club or federation's current safeguarding policy and know where to find it.",
        "I know who the designated safeguarding or welfare contact is and how to reach them.",
        "I know what I must do and who I must tell if a child tells me something worrying or I see concerning behaviour.",
        "My safeguarding training is current for my organisation, or I have booked it.",
        "I know my organisation's rules on lone contact with children, travel, changing rooms and messaging players, and I follow them.",
        "I know the head-injury steps: remove from play, do not judge severity myself, tell parents, wait for healthcare clearance.",
        "I have asked at least one player recently how training feels for them, and listened without defending my plan."
    };

    static final String[] LOAD_QUESTIONS = {
        "Do players get one or two days a week away from football? (AAP 2016, via AAP News summary)",
        "Do they get a few months a year away from the main sport, in blocks of about a month? (AAP 2016, via AAP News summary)",
        "Do they play for other teams or in other sports, and what is the total? (IOC 2015)",
        "Are older players sleeping enough around evening sessions and school? (IOC 2015)",
        "Who set the expectations for this player: the player, a parent or me? (IOC 2015, AAP 2016)"
    };

    static final String NOT_COMPLIANCE = "Not a compliance tool. This does not replace your federation's safeguarding rules, "
        + "required training or checks, or advice from medical professionals. Never enter names, contact details, birth dates or health information.";

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s().-]{7,}\\d");
    private static final Pattern HEALTH = Pattern.compile(
        "(diagnos|adhd|autis|asthma|diabet|epilep|anorex|bulimi|depress|anxiety disorder|medicat|self[- ]harm)", Pattern.CASE_INSENSITIVE);
    private static final Pattern FULL_NAME = Pattern.compile("^[A-Z][a-z]+ [A-Z][a-z]+$");

    /** Returns null when acceptable, otherwise the reason shown to the coach. */
    static String checkText(String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return "Enter something.";
        if (EMAIL.matcher(t).find()) return "Looks like an email address. Do not store contact details here.";
        if (PHONE.matcher(t).find()) return "Looks like a phone number or date. Do not store contact details or birth dates here.";
        if (HEALTH.matcher(t).find()) return "Looks like health information. Do not store health details here. Speak to parents and the right professional.";
        return null;
    }

    static String checkAlias(String alias) {
        String base = checkText(alias);
        if (base != null) return base;
        String a = alias.trim();
        if (a.length() > 20) return "Use a short alias or initials (20 characters max).";
        if (FULL_NAME.matcher(a).matches()) return "Looks like a full name. Use initials or a nickname only you understand, like 'Player 7'.";
        return null;
    }

    /** Flags for the weekly conversation check. Each ends with its basis. */
    static List<String> loadCheck(int fullDaysOffPerWeek, int weeksOffPerYear, int otherTeams) {
        List<String> flags = new ArrayList<>();
        if (fullDaysOffPerWeek < 1) flags.add("No full day off football in a typical week. The AAP summary suggests one or two days off per week. Check the week plan. (AAP 2016, News summary)");
        if (weeksOffPerYear < 12) flags.add("Under about three months a year off football. The AAP summary suggests at least three months, in blocks of one month. Check the season plan. (AAP 2016, News summary)");
        if (otherTeams > 0) flags.add("Players are also on other teams. Ask how much they really do in total. (IOC 2015, overuse from disproportionate load)");
        if (flags.isEmpty()) flags.add("Nothing stands out from these three numbers. They say nothing about how players feel or whether they are fit to play, so still ask them. (Coach judgement)");
        return flags;
    }

    /** Conversation prompt from the last up to three enjoyment ratings (1-5). Not a score. */
    static String enjoymentPrompt(List<Integer> ratings) {
        int n = ratings.size();
        if (n < 2) return "Not enough check-ins yet. Add a few before reading anything into the numbers.";
        List<Integer> last = ratings.subList(Math.max(0, n - 3), n);
        int low = 0;
        for (int r : last) if (r <= 2) low++;
        if (low >= 2) return "Low enjoyment more than once. Talk with the player about how training feels. Look at load, pressure and your own role. If it sounds like more than football, tell their parents or your welfare contact.";
        if (last.get(last.size() - 1) < last.get(0) - 1) return "Dropping. Ask open questions and listen before explaining it.";
        return "Steady or rising. Keep checking in and ask what is helping.";
    }

    /** Plain-text plan for sharing. Contains only what the coach entered. */
    static String planText(String alias, String ageLabel, String playerGoal, List<String> goalLines, String review) {
        StringBuilder b = new StringBuilder();
        b.append("Development plan: ").append(alias).append(" (").append(ageLabel).append(")\n");
        b.append("Player's own goal: ").append(playerGoal == null || playerGoal.isEmpty() ? "(not set yet)" : playerGoal).append("\nFocus:\n");
        if (goalLines.isEmpty()) b.append("- (none yet)\n");
        for (String g : goalLines) b.append("- ").append(g).append("\n");
        b.append("Planned review: ").append(review == null || review.isEmpty() ? "(not set)" : review);
        return b.toString();
    }
}
