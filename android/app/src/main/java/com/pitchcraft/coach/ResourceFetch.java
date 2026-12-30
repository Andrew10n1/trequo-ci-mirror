package com.pitchcraft.coach;
import java.util.*;
/** Live-fetch, fail-soft to cache. No keys in code: key supplied at runtime or source skipped. */
public final class ResourceFetch {
  public interface Fetcher { String get(String url, Map<String,String> headers) throws Exception; }
  public record Result(String sourceId,String body,long fetchedAtMs,boolean cached,String label) {}
  private final Fetcher fetcher; private final Map<String,Result> cache=new HashMap<>();
  public ResourceFetch(Fetcher f){ this.fetcher=f; }
  public static String openLigaUrl(String league,int season){ return "https://api.openligadb.de/getmatchdata/"+league+"/"+season; }
  public static String openMeteoUrl(double lat,double lon){ return "https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon+"&hourly=temperature_2m,precipitation,wind_speed_10m"; }
  public static String footballDataUrl(String comp){ return "https://api.football-data.org/v4/competitions/"+comp+"/matches"; }
  /** Returns fresh, else cached, else empty. Never throws to UI. */
  public Optional<Result> fetch(String sourceId,String url,String runtimeKey){
    var src=SourceRegistry.byId(sourceId);
    if(src.isEmpty()||!SourceRegistry.mayIngest(sourceId)) return Optional.empty();
    if(src.get().keyRequired()&&(runtimeKey==null||runtimeKey.isBlank())) return Optional.ofNullable(cache.get(sourceId));
    try{
      Map<String,String> h=runtimeKey==null?Map.of():Map.of("X-Auth-Token",runtimeKey);
      String body=fetcher.get(url,h);
      if(body==null||body.isBlank()) throw new IllegalStateException("empty");
      long now=System.currentTimeMillis();
      Result r=new Result(sourceId,body,now,false,SourceRegistry.label(sourceId,now,false));
      cache.put(sourceId,r); return Optional.of(r);
    }catch(Exception e){
      Result c=cache.get(sourceId);
      if(c==null) return Optional.empty();
      return Optional.of(new Result(c.sourceId(),c.body(),c.fetchedAtMs(),true,SourceRegistry.label(sourceId,c.fetchedAtMs(),true)));
    }
  }
  public void seedCache(Result r){ cache.put(r.sourceId(),r); }
}
