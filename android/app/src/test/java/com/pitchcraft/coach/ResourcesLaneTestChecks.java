package com.pitchcraft.coach;
import java.util.*;
public class ResourcesLaneTestChecks {
  @org.junit.Test public void laneChecksPass() throws Exception { main(new String[0]); }
  static int pass=0; static void ck(boolean b,String n){ if(!b) throw new AssertionError(n); pass++; }
  public static void main(String[] a) throws Exception {
    ck(SourceRegistry.all().size()==15,"15 sources");
    ck(SourceRegistry.mayIngest("openligadb"),"openliga ingest");
    ck(SourceRegistry.mayIngest("wyscout-figshare"),"wyscout ingest");
    for(String id:List.of("fbref","whoscored","sofascore","fotmob","transfermarkt","understat"))
      ck(!SourceRegistry.mayIngest(id),"link-out only "+id);
    ck(SourceRegistry.label("football-data",1000,false).contains("Delayed"),"delayed label");
    ck(SourceRegistry.label("openligadb",1000,true).contains("cached"),"cached label");
    ck(ResourceFetch.openLigaUrl("bl1",2026).contains("api.openligadb.de"),"openliga url");
    ck(ResourceFetch.openMeteoUrl(48.7,9.3).contains("open-meteo"),"meteo url");
    var ok=new ResourceFetch((u,h)->"{\"ok\":1}");
    ck(ok.fetch("openligadb","https://x",null).get().body().contains("ok"),"fetch ok");
    ck(ok.fetch("fbref","https://x",null).isEmpty(),"fetch link-out refused");
    ck(ok.fetch("football-data","https://x",null).isEmpty(),"key-required skipped without key");
    var bad=new ResourceFetch((u,h)->{throw new RuntimeException("offline");});
    ck(bad.fetch("openligadb","https://x",null).isEmpty(),"offline no cache empty");
    bad.seedCache(new ResourceFetch.Result("openligadb","cached-body",500,false,""));
    var c=bad.fetch("openligadb","https://x",null).get();
    ck(c.cached()&&c.body().equals("cached-body"),"fail-soft cache");
    ck(ResourceCards.coachingLibrary().size()==5,"5 coaching cards");
    ck(ResourceCards.linkOutStats().stream().allMatch(ResourceCards.Card::opensBrowser),"link-out opens browser");
    boolean threw=false; try{ ResourceCards.linkCard("uefa","x","y".repeat(91),"https://uefa.com"); }catch(IllegalArgumentException e){threw=true;}
    ck(threw,"cue length enforced");
    System.out.println(pass+"/"+pass+" passed");
  }
}
