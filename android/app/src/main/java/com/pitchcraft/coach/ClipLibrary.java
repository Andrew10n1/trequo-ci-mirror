package com.pitchcraft.coach;
import java.util.*;
/** Clip tagging + playlists + chapter bookmarks over official embeds.
 *  Stores video id + seconds + tags only. No footage download/hosting. */
public final class ClipLibrary {
  public enum Tag { PRESS, BUILD_UP, TRANSITION, SET_PIECE, DEFENDING, FINISHING, SHAPE, DECISION }
  public static final class Clip {
    public final String videoId; public final int startSec,endSec;
    public final EnumSet<Tag> tags; public final String label; // <=4 words
    Clip(String v,int a,int b,Collection<Tag>t,String l){videoId=v;startSec=a;endSec=b;
      tags=t.isEmpty()?EnumSet.noneOf(Tag.class):EnumSet.copyOf(t);label=l;}
    public int lengthSec(){return endSec-startSec;}
  }
  private final List<Clip> clips=new ArrayList<>();
  private final Map<String,List<Clip>> playlists=new LinkedHashMap<>();
  private final TreeMap<Integer,String> bookmarks=new TreeMap<>();
  public Clip add(String videoId,int start,int end,Collection<Tag>tags,String label){
    if(videoId==null||!videoId.matches("[A-Za-z0-9_-]{6,20}"))throw new IllegalArgumentException("videoId");
    if(start<0||end<=start)throw new IllegalArgumentException("range");
    if(label!=null&&label.trim().split("\\s+").length>4)throw new IllegalArgumentException("label<=4 words");
    Clip c=new Clip(videoId,start,end,tags,label==null?"":label.trim()); clips.add(c); return c;}
  public List<Clip> byTag(Tag t){List<Clip>o=new ArrayList<>();for(Clip c:clips)if(c.tags.contains(t))o.add(c);return o;}
  public void playlist(String name,List<Clip>items){playlists.put(name,new ArrayList<>(items));}
  public List<Clip> playlist(String name){return playlists.getOrDefault(name,List.of());}
  public int playlistSeconds(String name){int s=0;for(Clip c:playlist(name))s+=c.lengthSec();return s;}
  public void bookmark(int second,String chapter){if(second>=0)bookmarks.put(second,chapter);}
  public Map.Entry<Integer,String> chapterAt(int second){return bookmarks.floorEntry(second);}
  public List<Clip> all(){return Collections.unmodifiableList(clips);}
}
