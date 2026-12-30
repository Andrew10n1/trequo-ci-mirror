package com.pitchcraft.coach.tactics;
import java.util.*;
public class TacticsChecks{ static int pass=0;
 @org.junit.Test public void laneChecksPass() { main(new String[0]); }
 static void ok(boolean b,String n){ if(!b) throw new AssertionError(n); pass++; }
 public static void main(String[] a){
  List<TacticsPlan.Slot> s=new ArrayList<>(); String[] r={"GK","LB","LCB","RCB","RB","DM","LCM","RCM","LW","ST","RW"};
  double[][] xy={{.05,.5},{.25,.15},{.22,.38},{.22,.62},{.25,.85},{.42,.5},{.55,.35},{.55,.65},{.75,.15},{.82,.5},{.75,.85}};
  for(int i=0;i<11;i++) s.add(new TacticsPlan.Slot(r[i],xy[i][0],xy[i][1]));
  Map<TacticsPlan.Phase,TacticsPlan.Choice> c=Map.of(
    TacticsPlan.Phase.PRESSING,new TacticsPlan.Choice(TacticsPlan.Phase.PRESSING,"High press"),
    TacticsPlan.Phase.BUILD_UP,new TacticsPlan.Choice(TacticsPlan.Phase.BUILD_UP,"Build wide"),
    TacticsPlan.Phase.SET_PIECE,new TacticsPlan.Choice(TacticsPlan.Phase.SET_PIECE,"Near post"));
  TacticsPlan p=new TacticsPlan("4-3-3",s,c,1,false);
  ok(!p.committed(),"uncommitted");
  try{ TacticsFeedback.evaluate(p,new TacticsFeedback.Opponent("X",.5,.5,50,"StatsBomb")); ok(false,"feedback gate"); }catch(IllegalStateException e){ ok(true,"feedback gate"); }
  TacticsPlan pc=p.commit(); ok(pc.committed(),"commit");
  var v=TacticsFeedback.evaluate(pc,new TacticsFeedback.Opponent("X",.5,.5,50,"StatsBomb"));
  ok(v.size()==3,"3 verdicts"); ok(v.get(0).badge().contains("measured"),"measured badge");
  ok(TacticsFeedback.evaluate(pc,new TacticsFeedback.Opponent("X",.5,.5,0,"assumed")).get(0).badge().startsWith("assumed"),"assumed badge");
  ok(TacticsFeedback.evaluate(pc,new TacticsFeedback.Opponent("X",.5,.5,10,"Wyscout CC BY")).get(0).badge().startsWith("thin"),"thin badge");
  ok(TacticsFeedback.coachKChallenge(v).split("\\s+").length<=8,"coachK <=8 words");
  TacticsPlan p2=pc.iterate(s,c); ok(p2.version()==2&&!p2.committed(),"iterate v2");
  ok(pc.trainingProblem(TacticsFeedback.weakest(v)).split("\\s+").length<=6,"training link <=6");
  ok(p.teamWidth()>0.6,"width"); ok(p.teamHeight()>0.4&&p.teamHeight()<0.6,"height");
  try{ new TacticsPlan("x",s.subList(0,10),c,1,false); ok(false,"11 gate"); }catch(IllegalArgumentException e){ ok(true,"11 gate"); }
  try{ new TacticsPlan.Choice(TacticsPlan.Phase.PRESSING,"one two three four five"); ok(false,"label gate"); }catch(IllegalArgumentException e){ ok(true,"label gate"); }
  System.out.println(pass+"/"+pass+" checks passed"); } }
