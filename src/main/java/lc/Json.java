package lc;

import java.util.*;

/** Small JSON reader/writer. Also accepts 'c' strings and LeetCode's "_" (any value) placeholder. */
final class Json {
    static final Object ANY = new Object() {
        @Override public String toString() { return "_"; }
    };

    private final String s;
    private int i;

    private Json(String s) { this.s = s; }

    /** Returns null, Boolean, Long, Double, String, List, Map or {@link #ANY}. */
    static Object parse(String text) {
        Json p = new Json(text);
        Object v = p.value();
        p.ws();
        if (p.i < p.s.length()) throw p.bad("unexpected text");
        return v;
    }

    static boolean valid(String text) {
        try { parse(text); return true; } catch (IllegalArgumentException e) { return false; }
    }

    private IllegalArgumentException bad(String why) {
        return new IllegalArgumentException("Can't parse value (" + why + " at position " + i + "): " + s);
    }

    private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

    private boolean eat(char c) {
        ws();
        if (i < s.length() && s.charAt(i) == c) { i++; return true; }
        return false;
    }

    private void need(char c) { if (!eat(c)) throw bad("expected '" + c + "'"); }

    private Object value() {
        ws();
        if (i >= s.length()) throw bad("unexpected end");
        char c = s.charAt(i);
        if (c == '[') {
            i++;
            List<Object> list = new ArrayList<>();
            if (eat(']')) return list;
            do list.add(value()); while (eat(','));
            need(']');
            return list;
        }
        if (c == '{') {
            i++;
            Map<String, Object> map = new LinkedHashMap<>();
            if (eat('}')) return map;
            do {
                ws();
                Object key = value();
                need(':');
                map.put(String.valueOf(key), value());
            } while (eat(','));
            need('}');
            return map;
        }
        if (c == '"' || c == '\'') return string(c);
        int start = i;
        while (i < s.length() && ",]}: \t\r\n".indexOf(s.charAt(i)) < 0) i++;
        String token = s.substring(start, i);
        switch (token) {
            case "null": return null;
            case "true": return true;
            case "false": return false;
            case "_": return ANY;
            default:
        }
        if (token.matches("[+-]?\\d+")) {
            try { return Long.parseLong(token); } catch (NumberFormatException e) { return Double.parseDouble(token); }
        }
        if (token.matches("[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?")) return Double.parseDouble(token);
        i = start;
        throw bad("unexpected '" + token + "'");
    }

    private String string(char quote) {
        StringBuilder b = new StringBuilder();
        i++;
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == quote) return b.toString();
            if (c != '\\' || i >= s.length()) { b.append(c); continue; }
            char e = s.charAt(i++);
            switch (e) {
                case 'n': b.append('\n'); break;
                case 't': b.append('\t'); break;
                case 'r': b.append('\r'); break;
                case 'b': b.append('\b'); break;
                case 'f': b.append('\f'); break;
                case 'u':
                    try { b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); }
                    catch (RuntimeException x) { throw bad("bad \\u escape"); }
                    i += 4;
                    break;
                default: b.append(e);
            }
        }
        throw bad("unterminated string");
    }

    static String write(Object v) {
        StringBuilder b = new StringBuilder();
        write(v, b);
        return b.toString();
    }

    private static void write(Object v, StringBuilder b) {
        if (v instanceof String) {
            b.append('"');
            for (char c : ((String) v).toCharArray()) {
                if (c == '"' || c == '\\') b.append('\\').append(c);
                else if (c == '\n') b.append("\\n");
                else if (c == '\t') b.append("\\t");
                else if (c < 32) b.append(String.format("\\u%04x", (int) c));
                else b.append(c);
            }
            b.append('"');
        } else if (v instanceof Collection) {
            b.append('[');
            String sep = "";
            for (Object o : (Collection<?>) v) { b.append(sep); write(o, b); sep = ","; }
            b.append(']');
        } else if (v instanceof Map) {
            b.append('{');
            String sep = "";
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                b.append(sep); write(String.valueOf(e.getKey()), b); b.append(':'); write(e.getValue(), b); sep = ",";
            }
            b.append('}');
        } else b.append(v);
    }
}
