package com.pitchcraft.coach;
import java.util.*;
/** Draw layer over official embed / pitch diagram. Normalised 0..1 coords,
 *  resolution-independent. No footage stored: shapes + timestamp only. */
public final class Telestration {
  public enum Shape { ARROW, ZONE, SPOTLIGHT, FREEHAND }
  public static final class Mark {
    public final Shape shape; public final double[] pts; public final int atSecond;
    public final String cue; // <=6 words, text budget
    Mark(Shape s,double[] p,int t,String c){shape=s;pts=p.clone();atSecond=t;cue=c;}
  }
  private final List<Mark> marks=new ArrayList<>();
  public Mark add(Shape s,double[] pts,int atSecond,String cue){
    if(s==null) throw new IllegalArgumentException("shape");
    if(pts==null||pts.length<2||pts.length%2!=0||pts.length>512) throw new IllegalArgumentException("points");
    for(double v:pts) if(!(v>=0&&v<=1)) throw new IllegalArgumentException("normalised 0..1");
    if(s==Shape.ARROW&&pts.length!=4) throw new IllegalArgumentException("arrow=2 pts");
    if(s==Shape.ZONE&&pts.length!=4) throw new IllegalArgumentException("zone=rect");
    if(s==Shape.SPOTLIGHT&&pts.length!=2) throw new IllegalArgumentException("spotlight=centre");
    if(cue!=null&&(cue.trim().length()>120||cue.trim().split("\\s+").length>6)) throw new IllegalArgumentException("cue<=6 words");
    Mark m=new Mark(s,pts,Math.max(0,Math.min(21600,atSecond)),cue==null?"":cue.trim()); marks.add(m); return m;
  }
  public boolean undo(){ if(marks.isEmpty())return false; marks.remove(marks.size()-1); return true; }
  public void clear(){marks.clear();}
  public List<Mark> at(int second){List<Mark>o=new ArrayList<>();for(Mark m:marks)if(m.atSecond==second)o.add(m);return o;}
  public List<Mark> all(){return Collections.unmodifiableList(marks);}
  public String serialize(){StringBuilder b=new StringBuilder();
    for(Mark m:marks){b.append(m.shape).append('|').append(m.atSecond).append('|');
      for(double v:m.pts)b.append(String.format(Locale.US,"%.4f,",v));
      b.append('|').append(m.cue.replace("|"," ")).append('\n');} return b.toString();}
  public static Telestration parse(String s){Telestration t=new Telestration(); if(s==null)return t;
    for(String line:s.split("\n")){if(line.isBlank())continue; String[]p=line.split("\\|",-1);
      try{String[]v=Arrays.stream(p[2].split(",")).filter(x->!x.isEmpty()).toArray(String[]::new); double[]pts=new double[v.length];
        for(int i=0;i<pts.length;i++)pts[i]=Double.parseDouble(v[i]);
        t.add(Shape.valueOf(p[0]),pts,Integer.parseInt(p[1]),p.length>3?p[3]:"");}
      catch(Exception e){/* corrupt mark skipped, fail-soft */}} return t;}
}
