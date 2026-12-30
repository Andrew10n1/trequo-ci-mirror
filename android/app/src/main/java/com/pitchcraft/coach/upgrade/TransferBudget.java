package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.List;

/** Transfer budget consequences: fee is the headline, wages are the chain.
 *  Money in £m fees / £k-per-week wages. ASSUMED teaching priors. */
public final class TransferBudget {
    private double budgetM;
    private final double wageCapWeeklyK;
    private double wageBillWeeklyK;
    private double boardPressure; // 0..100

    public TransferBudget(double budgetM, double wageCapWeeklyK, double wageBillWeeklyK) {
        if (budgetM < 0 || wageCapWeeklyK <= 0) throw new IllegalArgumentException("budget");
        this.budgetM = budgetM; this.wageCapWeeklyK = wageCapWeeklyK;
        this.wageBillWeeklyK = wageBillWeeklyK;
    }

    public record Signing(boolean accepted, double totalCommitmentM, double annualCostM,
                          double budgetAfterM, double wageHeadroomK, double pressureAfter,
                          String verdict) {}

    /** Total commitment = fee + wages over contract. Overspend is allowed but
     *  board pressure rises - consequences, not a hard wall, teach more. */
    public Signing sign(double feeM, double wageWeeklyK, int contractYears) {
        if (feeM < 0 || wageWeeklyK < 0 || contractYears < 1) throw new IllegalArgumentException("signing");
        double wagesM = wageWeeklyK * 52.0 * contractYears / 1000.0;
        double total = feeM + wagesM;
        budgetM -= feeM;
        wageBillWeeklyK += wageWeeklyK;
        if (budgetM < 0) boardPressure += Math.min(40, -budgetM * 1.5);
        double overCap = wageBillWeeklyK - wageCapWeeklyK;
        if (overCap > 0) boardPressure += Math.min(30, overCap * 0.08);
        if (feeM > 0 && wagesM > feeM) boardPressure += 5; // wage-heavy deal
        boardPressure = PlayerState.clamp(boardPressure, 0, 100);
        String verdict = boardPressure >= 75 ? "Board demands a sale"
                : boardPressure >= 50 ? "Board watching spend"
                : overCap > 0 ? "Over wage cap" : "Within plan";
        return new Signing(true, total, total / contractYears, budgetM,
                wageCapWeeklyK - wageBillWeeklyK, boardPressure, verdict);
    }

    public Signing sell(double feeM, double wageWeeklyK) {
        budgetM += feeM;
        wageBillWeeklyK = Math.max(0, wageBillWeeklyK - wageWeeklyK);
        boardPressure = PlayerState.clamp(boardPressure - feeM * 0.8, 0, 100);
        return new Signing(true, -feeM, 0, budgetM,
                wageCapWeeklyK - wageBillWeeklyK, boardPressure, "Funds freed");
    }

    /** The consequence chain the UI shows after a signing, plain words. */
    public List<String> consequences() {
        List<String> out = new ArrayList<>();
        if (budgetM < 0) out.add("Overdrawn: next window starts in debt");
        if (wageBillWeeklyK > wageCapWeeklyK) out.add("Wage bill over cap: renewals get harder");
        if (boardPressure >= 75) out.add("Forced-sale risk: a starter may be sold for you");
        else if (boardPressure >= 50) out.add("Board pressure: results must justify spend");
        if (out.isEmpty()) out.add("Healthy: room to strengthen in January");
        out.add(PlayerState.HONESTY);
        return out;
    }

    public double budgetM() { return budgetM; }
    public double wageHeadroomK() { return wageCapWeeklyK - wageBillWeeklyK; }
    public double boardPressure() { return boardPressure; }
}
