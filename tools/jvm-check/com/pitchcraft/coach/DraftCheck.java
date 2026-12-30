package com.pitchcraft.coach;
import org.json.*;
public class DraftCheck { public static void main(String[] a) throws Exception {
 JSONObject r=new JSONObject("{\"id\":\"r1\",\"problem\":\"We lose the ball a lot in build-up\",\"principle\":\"Create passing lanes\",\"interpretation\":\"i\",\"alternative\":\"alt\",\"disprove\":\"dis\",\"action\":{\"measure\":\"m\",\"constraint\":\"Exercise rule: x\",\"steps\":[{\"stage\":\"Unopposed\",\"form\":\"f1.\",\"mins\":8,\"points\":[\"a\",\"b\"]},{\"stage\":\"Opposed\",\"form\":\"f2.\",\"mins\":12}]}}");
 JSONObject d=MatchReviewEngine.toSessionDraft(r,"U15",16); System.out.println(d);
 try{ r.put("principle","x"); MatchReviewEngine.toSessionDraft(r,"",0); System.out.println("NO THROW"); }catch(IllegalArgumentException e){System.out.println("throws ok");}
}}
