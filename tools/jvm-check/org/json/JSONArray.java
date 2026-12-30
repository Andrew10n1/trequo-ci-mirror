package org.json;
import java.util.ArrayList; import java.util.List;
public class JSONArray {
    final List<Object> list = new ArrayList<>();
    public JSONArray() {}
    public JSONArray(String s) throws JSONException { Object o = new Parser(s).parse(); if (!(o instanceof JSONArray)) throw new JSONException("not array"); list.addAll(((JSONArray) o).list); }
    public int length() { return list.size(); }
    public JSONArray put(Object v) { list.add(v); return this; }
    public Object opt(int i) { return i >= 0 && i < list.size() ? list.get(i) : null; }
    public JSONObject optJSONObject(int i) { Object o = opt(i); return o instanceof JSONObject ? (JSONObject) o : null; }
    public JSONArray optJSONArray(int i) { Object o = opt(i); return o instanceof JSONArray ? (JSONArray) o : null; }
    public String optString(int i) { Object o = opt(i); return o == null ? "" : String.valueOf(o); }
    public JSONObject getJSONObject(int i) throws JSONException { JSONObject o = optJSONObject(i); if (o == null) throw new JSONException("no object"); return o; }
    @Override public String toString() { StringBuilder b = new StringBuilder("["); for (int i = 0; i < list.size(); i++) { if (i > 0) b.append(','); b.append(JSONObject.render(list.get(i))); } return b.append(']').toString(); }
}
