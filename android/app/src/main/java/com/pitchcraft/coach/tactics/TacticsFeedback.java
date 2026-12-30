package com.pitchcraft.coach.tactics;
import java.util.*;
/** Feedback vs opponent profile + model honesty. No feedback before commit. */
public final class TacticsFeedback {
  public record Opponent(String name,double pressIntensity,double buildUpRisk,int n,String source){
    public Opponent{ if(n<0) throw new IllegalArgumentException("n"); Objects.requireNonNull(source); } }
  public record Verdict(TacticsPlan.Phase phase,int score,String badge,String cue){} // score 0..4 process
  public static List<Verdict> evaluate(TacticsPlan plan,Opponent opp){
    if(!plan.committed()) throw new IllegalStateException("commit before feedback");
    String badge = opp.n()>=30 ? "measured · n="+opp.n()+" · "+opp.source()
                 : opp.n()>0   ? "thin · n="+opp.n()+" · "+opp.source()
                               : "assumed · "+opp.source();
    List<Verdict> out=new ArrayList<>();
    // Pressing: high line vs intense press opponent is risky unless compact width
    int press = plan.teamHeight()>0.62 && opp.pressIntensity()>0.7 ? 1 : plan.teamHeight()>0.55?3:2;
    out.add(new Verdict(TacticsPlan.Phase.PRESSING,press,badge, press<=1?"Line too high":"Press fits"));
    int build = opp.buildUpRisk()>0.7 && plan.teamWidth()<0.55 ? 1 : 3;
    out.add(new Verdict(TacticsPlan.Phase.BUILD_UP,build,badge, build<=1?"Too narrow":"Width ok"));
    out.add(new Verdict(TacticsPlan.Phase.SET_PIECE,2,badge,"Routine named"));
    return List.copyOf(out); }
  public static TacticsPlan.Phase weakest(List<Verdict> v){ return v.stream().min(Comparator.comparingInt(Verdict::score)).orElseThrow().phase(); }
  /** Coach K challenge: one question, <=8 words, targets weakest phase. */
  public static String coachKChallenge(List<Verdict> v){ return switch(weakest(v)){
    case PRESSING -> "What if they play through?"; case BUILD_UP -> "Where is your free man?"; case SET_PIECE -> "Who attacks second ball?"; }; }
}
