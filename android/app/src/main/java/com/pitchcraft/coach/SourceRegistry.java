package com.pitchcraft.coach;
import java.util.*;
/** Honesty-first source registry. No surface renders data without a label. */
public final class SourceRegistry {
  public enum Mode { API, EMBED, LINK_CARD, LINK_OUT_ONLY, OFFLINE_DATASET }
  public record Source(String id,String name,String licence,Mode mode,String badge,String attribution,boolean keyRequired) {}
  private static final List<Source> SOURCES = List.of(
    new Source("openligadb","OpenLigaDB","ODbL 1.0",Mode.API,"Community — may lag","Data: OpenLigaDB, ODbL 1.0",false),
    new Source("football-data","football-data.org","Free tier (re-check terms)",Mode.API,"Delayed — not live","Data: football-data.org (delayed)",true),
    new Source("open-meteo","Open-Meteo","CC BY 4.0",Mode.API,"Weather","Weather: Open-Meteo, CC BY 4.0",false),
    new Source("wyscout-figshare","Wyscout events (figshare)","CC BY 4.0",Mode.OFFLINE_DATASET,"Historical 2016–18","Wyscout/figshare, CC BY 4.0, doi:10.6084/m9.figshare.c.4415000",false),
    new Source("uefa","UEFA","Link only",Mode.LINK_CARD,"Official","UEFA — link, own-words layer",false),
    new Source("fifa","FIFA Training Centre","Link + short credit",Mode.LINK_CARD,"Official","FIFA Training Centre — link",false),
    new Source("dfb","DFB","Link only",Mode.LINK_CARD,"Official","DFB — link, own-words layer",false),
    new Source("fa","FA Learning","Link only",Mode.LINK_CARD,"Official","FA Learning — link",false),
    new Source("tifo","Tifo Football","Official YouTube embed",Mode.EMBED,"Video","Tifo Football via YouTube",false),
    new Source("fbref","FBref","No ingestion",Mode.LINK_OUT_ONLY,"Link out","FBref — opens in browser",false),
    new Source("whoscored","WhoScored","No ingestion",Mode.LINK_OUT_ONLY,"Link out","WhoScored — opens in browser",false),
    new Source("sofascore","Sofascore","No ingestion",Mode.LINK_OUT_ONLY,"Link out","Sofascore — opens in browser",false),
    new Source("fotmob","FotMob","No ingestion",Mode.LINK_OUT_ONLY,"Link out","FotMob — opens in browser",false),
    new Source("transfermarkt","Transfermarkt","No ingestion",Mode.LINK_OUT_ONLY,"Link out","Transfermarkt — opens in browser",false),
    new Source("understat","Understat","No ingestion (offline)",Mode.LINK_OUT_ONLY,"Link out","Understat — opens in browser",false)
  );
  public static List<Source> all(){ return SOURCES; }
  public static Optional<Source> byId(String id){ return SOURCES.stream().filter(s->s.id().equals(id)).findFirst(); }
  /** Ingestion allowed only for API/OFFLINE sources; link-out never. */
  public static boolean mayIngest(String id){ return byId(id).map(s->s.mode()==Mode.API||s.mode()==Mode.OFFLINE_DATASET).orElse(false); }
  /** Label every surface must show: badge + attribution + fetched-at or cached. */
  public static String label(String id,long fetchedAtMs,boolean cached){
    Source s=byId(id).orElseThrow(()->new IllegalArgumentException("unknown source "+id));
    String when = fetchedAtMs<=0 ? "not fetched yet" : (cached?"cached ":"")+"fetched "+new Date(fetchedAtMs).toInstant();
    return s.badge()+" · "+s.attribution()+" · "+when;
  }
}
