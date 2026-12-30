package com.pitchcraft.coach;
/** Immersive premium UI/UX contract 15 Dec 2026, updated 16 Dec 2026 to the owner's decisions. Pure Java; merger wires via PremiumUi only.
 *  Signature: gold minute numeral + hairline pitch diagram + one serif cue.
 *  Material: per-tab colour worlds (TrequoWorld); base ground #201438, violet accent #B896FF.
 *  Gradients and soft glows ARE allowed (owner, 16 Dec 2026). The system reduced-motion setting is IGNORED (owner, 16 Dec 2026). */
public final class UiUxSpec {
  private UiUxSpec(){}
  // Text budget: headline + labels + numbers. Paragraphs behind tap only.
  public static final int HEADLINE_MAX_CHARS=42, CUE_MAX_CHARS=64, LABEL_MAX_CHARS=24, KICKER_MAX_PER_SCREEN=1;
  public static final double HERO_MAX_VIEWPORT=0.32; // audit: Decide hero was ~55%, board below fold
  public static final int GOLD_PRIMARIES_PER_SCREEN=1, MIN_TOUCH_DP=48, MIN_META_SP=14; // drill meta was 12-13sp
  public static final int CUE_PITCHSIDE_MIN_SP=20;
  public static boolean textOk(String h,String cue){return h!=null&&h.length()<=HEADLINE_MAX_CHARS&&cue!=null&&cue.length()<=CUE_MAX_CHARS&&!cue.contains("\n\n");}
  public static boolean heroOk(double frac){return frac>0&&frac<=HERO_MAX_VIEWPORT;}
  // Emil motion (manual principles): ease-out enter, <300ms UI, press scale .97, never scale(0). Reduced motion is ignored (owner, 16 Dec 2026).
  public static final int PRESS_MS=140, ENTER_MS=220, EXIT_MS=180, SHEET_MS=380, STAGGER_MS=40;
  public static final double PRESS_SCALE=0.97, ENTER_FROM_SCALE=0.95;
  public static boolean motionOk(int ms,boolean sheet){return ms>0&&ms<=(sheet?500:300);}
  /** Owner decision 16 Dec 2026: the reduced-motion flag no longer shortens anything; the argument is kept for call compatibility. */
  public static int duration(boolean reducedMotion,int normalMs){return normalMs;}
  public static final boolean GRADIENTS_ALLOWED=true, GLOWS_ALLOWED=true, REDUCED_MOTION_HONOURED=false;
  // Typography: weights 400/500 only (Unslop), sentence case labels, tabular numerals for stats/minutes
  public static final int[] WEIGHTS={400,500};
  public static final int DISPLAY_SP=34, HEADLINE_SP=24, BODY_SP=16, LABEL_SP=14, NUMERAL_SP=40;
  public static boolean sentenceCase(String s){return s!=null&&!s.equals(s.toUpperCase(java.util.Locale.ROOT))||s.length()<=3;}
  // Photo immersion: real photos only, meaning slot fixed, photo rotates; licence-unverified = filtered, never shown
  public record PhotoSlot(String meaning,String person,boolean licenceVerified){
    public boolean show(){return licenceVerified;}
  }
  public static final PhotoSlot[] SLOTS={
    new PhotoSlot("Build the game.","Guardiola",false),new PhotoSlot("Press with conviction.","Klopp",false),
    new PhotoSlot("See it first.","Cruyff",false),new PhotoSlot("Study everything.","Bielsa",false),
    new PhotoSlot("Build the week.","Arsenal",false)};
  public enum Lane{HEUTE,ANALYSE,MY_TEAM,PLAN,COACH_K,MOTION,PHOTO,TYPOGRAPHY}
  public record Screen(Lane lane,String headline,String cue,String primary,double heroFrac,String visual){
    public boolean ok(){return textOk(headline,cue)&&heroOk(heroFrac)&&primary!=null&&!primary.isBlank();}
  }
  public static final Screen[] SCREENS={
    new Screen(Lane.HEUTE,"Today: hold it under pressure","One problem. One session. Pitch-ready.","Design my session",0.28,"photo strip + gold minute"),
    new Screen(Lane.ANALYSE,"Analyse match","Pick any match. Commit, then feedback.","Analyse",0.24,"pitch canvas, pass map overlay"),
    new Screen(Lane.MY_TEAM,"My team","Squad, tactics, season, decisions.","Manage team",0.24,"formation pitch, hairline"),
    new Screen(Lane.PLAN,"Plan training","Problem to pitch in one route.","Take to pitch",0.20,"minute rail + pitch cards"),
    new Screen(Lane.COACH_K,"Coach K","One challenge. Your call first.","Answer Coach K",0.18,"photo strip, context chip")};
}
