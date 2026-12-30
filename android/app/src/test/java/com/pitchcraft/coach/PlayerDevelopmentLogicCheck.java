package com.pitchcraft.coach;

import java.util.Arrays;

/* Plain-Java checks for PlayerDevelopmentLogic. Run: javac -d out PlayerDevelopmentLogic*.java && java -cp out com.pitchcraft.coach.PlayerDevelopmentLogicCheck */
public final class PlayerDevelopmentLogicCheck {
    @org.junit.Test public void laneChecksPass() { main(new String[0]); }
    static int failures = 0;
    static void check(boolean ok, String name) { if (!ok) { failures++; System.out.println("FAIL " + name); } else System.out.println("ok   " + name); }
    public static void main(String[] a) {
        check(PlayerDevelopmentLogic.checkText("mail a@b.com") != null, "email rejected");
        check(PlayerDevelopmentLogic.checkText("call +490000000000") != null, "phone rejected");
        check(PlayerDevelopmentLogic.checkText("has asthma") != null, "health word rejected");
        check(PlayerDevelopmentLogic.checkText("scan before receiving") == null, "plain text accepted");
        check(PlayerDevelopmentLogic.checkAlias("John Smith") != null, "full name rejected");
        check(PlayerDevelopmentLogic.checkAlias("Player 7") == null, "alias accepted");
        check(PlayerDevelopmentLogic.checkAlias("A very long alias that is too long") != null, "long alias rejected");
        check(PlayerDevelopmentLogic.loadCheck(0, 4, 1).size() == 3, "three flags");
        check(PlayerDevelopmentLogic.loadCheck(2, 13, 0).get(0).startsWith("Nothing stands out"), "ok state");
        check(PlayerDevelopmentLogic.enjoymentPrompt(Arrays.asList(2, 1)).startsWith("Low"), "low trend");
        check(PlayerDevelopmentLogic.enjoymentPrompt(Arrays.asList(3)).startsWith("Not enough"), "few ratings");
        check(PlayerDevelopmentLogic.SAFEGUARDING_IDS.length == PlayerDevelopmentLogic.SAFEGUARDING_QUESTIONS.length, "safeguarding arrays aligned");
        check(PlayerDevelopmentLogic.AGE_IDS.length == PlayerDevelopmentLogic.AGE_LABELS.length, "age arrays aligned");
        check(!String.join(" ", PlayerDevelopmentLogic.SAFEGUARDING_QUESTIONS).toLowerCase().matches(".*(certif|accredit|guarantee|compliant).*"), "no compliance claims");
        String plan = PlayerDevelopmentLogic.planText("P7", "Under 12", "", Arrays.asList("tactical: scan"), "");
        check(plan.contains("Development plan: P7 (Under 12)") && plan.contains("(not set yet)") && plan.contains("- tactical: scan") && plan.endsWith("(not set)"), "plan text");
        check(PlayerDevelopmentLogic.AREA_IDS.length == PlayerDevelopmentLogic.AREA_LABELS.length, "area arrays aligned");
        String lim = String.join(" ", PlayerDevelopmentLogic.LIMITS);
        check(lim.contains("Safeguarding concerns are different") && lim.contains("never tell a person who may be involved") && !lim.contains("family or safety concerns"), "limits separate safeguarding from medical");
        // Lane F-01: AssertionError, not a process exit (exit kills the JUnit fork).
        if (failures > 0) throw new AssertionError(failures + " PlayerDevelopmentLogic checks failed");
    }
}
