package com.pitchcraft.coach;
import java.util.*;
public class TelestrationTestChecks {
  @org.junit.Test public void laneChecksPass() { main(new String[0]); }
  static int n=0; static void ok(boolean b,String m){n++;if(!b)throw new AssertionError(m);}
  static void bad(Runnable r,String m){n++;try{r.run();throw new AssertionError(m);}catch(IllegalArgumentException e){}}
  public static void main(String[]a){
    Telestration t=new Telestration();
    t.add(Telestration.Shape.ARROW,new double[]{.2,.5,.8,.5},754,"run behind");
    t.add(Telestration.Shape.ZONE,new double[]{.6,.2,.9,.8},754,"");
    t.add(Telestration.Shape.SPOTLIGHT,new double[]{.5,.5},900,"free man");
    t.add(Telestration.Shape.FREEHAND,new double[]{.1,.1,.2,.2,.3,.1},900,"");
    ok(t.all().size()==4,"marks"); ok(t.at(754).size()==2,"at second");
    bad(()->t.add(Telestration.Shape.ARROW,new double[]{.2,.5},1,""),"arrow pts");
    bad(()->t.add(Telestration.Shape.ZONE,new double[]{.2,.5,1.4,.5},1,""),"normalised");
    bad(()->t.add(Telestration.Shape.ARROW,new double[]{.2,.5,.8,.5},1,"one two three four five six seven"),"cue budget");
    ok(t.undo()&&t.all().size()==3,"undo");
    Telestration r=Telestration.parse(t.serialize()+"GARBAGE\n");
    ok(r.all().size()==3,"roundtrip+failsoft"); ok(r.at(754).get(0).cue.equals("run behind"),"cue kept");
    ClipLibrary lib=new ClipLibrary();
    ClipLibrary.Clip c1=lib.add("dQw4w9WgXcQ",754,790,List.of(ClipLibrary.Tag.PRESS),"high press");
    lib.add("dQw4w9WgXcQ",900,930,List.of(ClipLibrary.Tag.PRESS,ClipLibrary.Tag.TRANSITION),"counter");
    ok(lib.byTag(ClipLibrary.Tag.PRESS).size()==2,"tag filter");
    ok(c1.lengthSec()==36,"length");
    bad(()->lib.add("bad id!",0,10,List.of(),""),"videoId");
    bad(()->lib.add("dQw4w9WgXcQ",10,10,List.of(),""),"range");
    lib.playlist("Pressing",lib.byTag(ClipLibrary.Tag.PRESS));
    ok(lib.playlistSeconds("Pressing")==66,"playlist seconds");
    lib.bookmark(0,"Shape"); lib.bookmark(754,"Press");
    ok(lib.chapterAt(800).getValue().equals("Press"),"chapter");
    ok(lib.chapterAt(100).getValue().equals("Shape"),"chapter floor");
    List<SessionPdfExport.Page> pages=SessionPdfExport.build("Session",t,lib);
    ok(pages.size()==4,"pdf pages"); // 2 mark-seconds + 2 clips
    ok(pages.get(2).embedUrl.contains("youtube-nocookie"),"embed link only");
    ok(pages.get(0).minute==12,"gold minute");
    ok(SessionPdfExport.build("Empty",new Telestration(),new ClipLibrary()).size()==1,"empty pdf");
    System.out.println(n+"/"+n+" passed");
  }
}
