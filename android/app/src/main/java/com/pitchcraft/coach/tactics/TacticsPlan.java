package com.pitchcraft.coach.tactics;
import java.util.*;
/** My team tactics plan on pitch canvas. PremiumUi only at wiring; text budget enforced. */
public final class TacticsPlan {
  public enum Phase { PRESSING, BUILD_UP, SET_PIECE }
  public record Slot(String role,double x,double y){ // normalised 0..1 pitch coords
    public Slot{ Objects.requireNonNull(role); if(x<0||x>1||y<0||y>1) throw new IllegalArgumentException("coords"); if(role.length()>12) throw new IllegalArgumentException("role label"); } }
  public record Choice(Phase phase,String label){ public Choice{ if(label==null||label.isBlank()||label.split("\\s+").length>4) throw new IllegalArgumentException("label <=4 words"); } }
  private final String formation; private final List<Slot> slots; private final EnumMap<Phase,Choice> choices;
  private final int version; private final boolean committed;
  public TacticsPlan(String formation,List<Slot> slots,Map<Phase,Choice> choices,int version,boolean committed){
    if(slots.size()!=11) throw new IllegalArgumentException("11 slots");
    if(new HashSet<>(slots.stream().map(Slot::role).collect(java.util.stream.Collectors.toList())).size()!=11) throw new IllegalArgumentException("unique roles");
    for(Phase p:Phase.values()) if(!choices.containsKey(p)) throw new IllegalArgumentException("missing "+p);
    this.formation=formation; this.slots=List.copyOf(slots); this.choices=new EnumMap<>(choices); this.version=version; this.committed=committed; }
  public TacticsPlan commit(){ return new TacticsPlan(formation,slots,choices,version,true); }
  public TacticsPlan iterate(List<Slot> s,Map<Phase,Choice> c){ if(!committed) throw new IllegalStateException("commit before iterate");
    return new TacticsPlan(formation,s,c,version+1,false); }
  public double teamHeight(){ return slots.stream().mapToDouble(Slot::x).average().orElse(0); }
  public double teamWidth(){ return slots.stream().mapToDouble(Slot::y).max().orElse(0)-slots.stream().mapToDouble(Slot::y).min().orElse(0); }
  public String formation(){return formation;} public List<Slot> slots(){return slots;} public Map<Phase,Choice> choices(){return Map.copyOf(choices);}
  public int version(){return version;} public boolean committed(){return committed;}
  /** Link to Plan training: problem headline <=6 words derived from weakest phase label. */
  public String trainingProblem(Phase weakest){ return "Train "+choices.get(weakest).label().toLowerCase(Locale.ROOT); }
}
