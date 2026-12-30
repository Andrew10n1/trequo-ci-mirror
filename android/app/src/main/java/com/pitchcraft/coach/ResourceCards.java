package com.pitchcraft.coach;
import java.util.*;
/** Premium card model: headline + badge + one own-words cue. No paragraphs, no copied text. */
public final class ResourceCards {
  public record Card(String sourceId,String headline,String badge,String cue,String url,boolean opensBrowser) {}
  public static Card linkCard(String sourceId,String headline,String ownWordsCue,String url){
    var s=SourceRegistry.byId(sourceId).orElseThrow(()->new IllegalArgumentException(sourceId));
    if(s.mode()==SourceRegistry.Mode.API) throw new IllegalArgumentException("API source is not a link card");
    if(ownWordsCue==null||ownWordsCue.length()>90) throw new IllegalArgumentException("cue: own words, <=90 chars");
    if(url==null||!url.startsWith("https://")) throw new IllegalArgumentException("https only");
    return new Card(sourceId,headline,s.badge(),ownWordsCue,url,s.mode()==SourceRegistry.Mode.LINK_OUT_ONLY);
  }
  public static List<Card> coachingLibrary(){
    return List.of(
      linkCard("uefa","UEFA coaching","Official session ideas — try one drill this week.","https://www.uefa.com/"),
      linkCard("fifa","FIFA Training Centre","Global training library — pick one theme.","https://www.fifatrainingcentre.com/"),
      linkCard("dfb","DFB training","German pathway sessions — compare with yours.","https://www.dfb.de/"),
      linkCard("fa","FA Learning","English coaching pathway — one idea to steal.","https://learn.englandfootball.com/"),
      linkCard("tifo","Tifo Football","Tactics explained visually — watch, then commit.","https://www.youtube.com/@tifo"));
  }
  public static List<Card> linkOutStats(){
    return List.of("fbref","whoscored","sofascore","fotmob","transfermarkt","understat").stream()
      .map(id->linkCard(id,SourceRegistry.byId(id).get().name(),"Opens in browser — terms bar ingestion.","https://"+id+".com/")).collect(java.util.stream.Collectors.toList());
  }
}
