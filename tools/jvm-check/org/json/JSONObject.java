package org.json;
import java.util.*;
public class JSONObject {
    final LinkedHashMap<String, Object> map = new LinkedHashMap<>();
    public JSONObject() {}
    public JSONObject(String s) throws JSONException { Object o = new Parser(s).parse(); if (!(o instanceof JSONObject)) throw new JSONException("not object"); map.putAll(((JSONObject) o).map); }
    public JSONObject put(String k, Object v) throws JSONException { if (v == null) map.remove(k); else map.put(k, v); return this; }
    public JSONObject put(String k, boolean v) throws JSONException { map.put(k, v); return this; }
    public JSONObject put(String k, int v) throws JSONException { map.put(k, (long) v); return this; }
    public JSONObject put(String k, long v) throws JSONException { map.put(k, v); return this; }
    public boolean has(String k) { return map.containsKey(k); }
    public Object opt(String k) { return map.get(k); }
    public String optString(String k) { return optString(k, ""); }
    public String optString(String k, String d) { Object o = map.get(k); return o == null ? d : String.valueOf(o); }
    public int optInt(String k) { return optInt(k, 0); }
    public int optInt(String k, int d) { Object o = map.get(k); return o instanceof Number ? ((Number) o).intValue() : d; }
    public double optDouble(String k) { return optDouble(k, Double.NaN); }
    public long optLong(String k) { return optLong(k, 0L); }
    public long optLong(String k, long d) { Object o = map.get(k); return o instanceof Number ? ((Number) o).longValue() : d; }
    public double optDouble(String k, double d) { Object o = map.get(k); return o instanceof Number ? ((Number) o).doubleValue() : d; }
    public boolean optBoolean(String k) { Object o = map.get(k); return o instanceof Boolean && (Boolean) o; }
    public JSONObject optJSONObject(String k) { Object o = map.get(k); return o instanceof JSONObject ? (JSONObject) o : null; }
    public JSONArray optJSONArray(String k) { Object o = map.get(k); return o instanceof JSONArray ? (JSONArray) o : null; }
    public Iterator<String> keys() { return new ArrayList<>(map.keySet()).iterator(); }
    static String render(Object v) {
        if (v == null) return "null";
        if (v instanceof String) { StringBuilder b = new StringBuilder("\""); for (char c : ((String) v).toCharArray()) { if (c == '"' || c == '\\') b.append('\\').append(c); else if (c == '\n') b.append("\\n"); else if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); } return b.append('"').toString(); }
        return String.valueOf(v);
    }
    @Override public String toString() { StringBuilder b = new StringBuilder("{"); boolean f = true; for (Map.Entry<String, Object> e : map.entrySet()) { if (!f) b.append(','); f = false; b.append(render(e.getKey())).append(':').append(render(e.getValue())); } return b.append('}').toString(); }
}
