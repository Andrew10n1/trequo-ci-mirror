package com.pitchcraft.coach;

import java.util.*;
/**
 * The one place that says which door leads where. Owner decision (final): "My team" is a single
 * home whose four doors are squad, tactics, season and decisions; Drills belongs to Plan training.
 * Every home here must be a page the shipped app actually opens, so the map cannot drift from the
 * navigation again — ClarityMapTest checks each home against MainActivity.showPage.
 */
public final class ClarityMap {
  /** id, label, cue, home, verb, child-of-home. A child is a door inside another home. */
  public record Surface(String id,String label,String cue,String home,String verb,boolean child){}

  static final List<Surface> ALL=List.of(
    new Surface("session","Plan training","Problem to pitch","Plan training","Design my session",false),
    new Surface("drills","Drills","Repeat the pattern","Plan training","Open drills",true),
    new Surface("team","My team","Squad and season","My team","Manage team",false),
    new Surface("squad","Squad","Players and welfare","My team","Open squad",true),
    new Surface("tactics","Tactics","Shape and principles","My team","Open tactics",true),
    new Surface("season","Season","Fixtures and cycle","My team","Open season",true),
    new Surface("decisions","Decisions","Today's decision","My team","Open decisions",true),
    new Surface("gamelab","Decide","Commit, then feedback","Decide","Play decision",false),
    new Surface("analyse","Analyse match","Any match, guided","Study","Analyse",false),
    new Surface("models","Numbers","xT, value, set pieces","Study","Read numbers",true));

  /** Each home is a page key MainActivity.showPage handles. */
  static final Map<String,String> HOME_PAGE=Map.of(
    "Plan training","create",
    "My team","players",
    "Decide","decide",
    "Study","study");

  static final Map<String,String> RETIRED=Map.of(
    "Session Designer","Plan training","Session Builder","Plan training",
    "Create chapters","Plan training","Drill Library","Plan training",
    "GameLab","Decide","Match Simulator","My team","Data Analysis","Analyse match");

  public static String label(String old){return RETIRED.getOrDefault(old,old);}

  /** Two top-level surfaces may not claim the same home; children live inside theirs. */
  public static boolean uniqueHomes(){
    Set<String> homes=new HashSet<>();
    for(Surface x:ALL){
      if(!HOME_PAGE.containsKey(x.home()))return false;
      if(x.child())continue;
      if(!homes.add(x.home()))return false;
    }
    return true;
  }

  /** A child must sit inside a home that a top-level surface actually owns. */
  static boolean childrenInsideOwnedHome(){
    Set<String> homes=new HashSet<>();
    for(Surface x:ALL)if(!x.child())homes.add(x.home());
    for(Surface x:ALL)if(x.child()&&!homes.contains(x.home()))return false;
    return true;
  }

  /** Every home has exactly one top-level door, so no label is reachable twice. */
  static boolean oneOwnerPerHome(){return uniqueHomes()&&childrenInsideOwnedHome();}

  public static boolean textBudget(){for(Surface x:ALL){if(x.label().split(" ").length>2||x.cue().split(" ").length>4)return false;}return true;}

  /** Labels are unique; a reader never sees the same door name twice. */
  static boolean uniqueLabels(){return ALL.stream().map(Surface::label).distinct().count()==ALL.size();}

}
