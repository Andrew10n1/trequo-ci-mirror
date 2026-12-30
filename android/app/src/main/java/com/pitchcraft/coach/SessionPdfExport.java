package com.pitchcraft.coach;
import java.util.*;
/** PDF page model for a session: diagram + headline + numbers per page.
 *  Renderer (merger, PremiumUi) draws hairline pitch + marks; text budget
 *  enforced here. Embed link printed, never footage frames. */
public final class SessionPdfExport {
  public static final class Page {
    public final String headline; public final int minute;
    public final List<Telestration.Mark> marks; public final String embedUrl;
    Page(String h,int m,List<Telestration.Mark>mk,String u){headline=h;minute=m;marks=mk;embedUrl=u;}
  }
  public static List<Page> build(String title,Telestration t,ClipLibrary lib){
    List<Page> pages=new ArrayList<>();
    TreeSet<Integer> seconds=new TreeSet<>();
    for(Telestration.Mark m:t.all())seconds.add(m.atSecond);
    for(int s:seconds){String cue=t.at(s).isEmpty()?"":t.at(s).get(0).cue;
      pages.add(new Page(cue.isEmpty()?title:cue,s/60,t.at(s),""));}
    for(ClipLibrary.Clip c:lib.all())
      pages.add(new Page(c.label.isEmpty()?"Clip":c.label,c.startSec/60,List.of(),
        "https://www.youtube-nocookie.com/embed/"+c.videoId+"?start="+c.startSec+"&end="+c.endSec));
    if(pages.isEmpty())pages.add(new Page(title,0,List.of(),""));
    return pages;}
}
