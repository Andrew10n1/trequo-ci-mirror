package org.json;
class Parser {
    final String s; int i = 0;
    Parser(String s) { this.s = s; }
    Object parse() throws JSONException { Object v = value(); ws(); if (i != s.length()) throw new JSONException("trailing"); return v; }
    void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    Object value() throws JSONException {
        ws(); if (i >= s.length()) throw new JSONException("eof"); char c = s.charAt(i);
        if (c == '{') { i++; JSONObject o = new JSONObject(); ws(); if (s.charAt(i) == '}') { i++; return o; }
            while (true) { ws(); String k = str(); ws(); expect(':'); o.map.put(k, value()); ws(); if (s.charAt(i) == ',') { i++; continue; } expect('}'); return o; } }
        if (c == '[') { i++; JSONArray a = new JSONArray(); ws(); if (s.charAt(i) == ']') { i++; return a; }
            while (true) { a.list.add(value()); ws(); if (s.charAt(i) == ',') { i++; continue; } expect(']'); return a; } }
        if (c == '"') return str();
        if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
        if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
        if (s.startsWith("null", i)) { i += 4; return null; }
        int st = i; while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        String n = s.substring(st, i); if (n.isEmpty()) throw new JSONException("bad token at " + st);
        if (n.contains(".") || n.contains("e") || n.contains("E")) return Double.valueOf(n); return Long.valueOf(n);
    }
    void expect(char c) throws JSONException { if (i >= s.length() || s.charAt(i) != c) throw new JSONException("expected " + c + " at " + i); i++; }
    String str() throws JSONException {
        expect('"'); StringBuilder b = new StringBuilder();
        while (s.charAt(i) != '"') { char c = s.charAt(i++); if (c == '\\') { char e = s.charAt(i++); switch (e) { case 'n': b.append('\n'); break; case 't': b.append('\t'); break; case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break; default: b.append(e); } } else b.append(c); }
        i++; return b.toString();
    }
}
