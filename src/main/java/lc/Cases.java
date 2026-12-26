package lc;

import java.util.*;
import java.util.regex.*;

/** The parsed form of a cases.txt file. The format is described in README.md. */
final class Cases {
    /** A value with an optional parameter name ("nums = [1,2]"). */
    static final class Arg {
        final String name, value;
        Arg(String name, String value) { this.name = name; this.value = value.trim(); }
        @Override public String toString() { return name == null ? value : name + " = " + value; }
    }

    static final class Case {
        final int line;
        final List<Arg> inputs = new ArrayList<>();
        /** Acceptable outputs; empty means "just show me the result". */
        final List<String> expected = new ArrayList<>();
        Case(int line) { this.line = line; }
    }

    private static final Pattern NAMED = Pattern.compile("^\\s*([A-Za-z_]\\w*)\\s*=(?![=>])\\s*(.*)$", Pattern.DOTALL);
    private static final Pattern META = Pattern.compile("^#\\s*(class|method|compare|timeout)\\s*:\\s*(\\S+)\\s*$");

    final Map<String, String> meta = new HashMap<>();
    final List<Case> cases = new ArrayList<>();

    static Cases parse(String text) {
        Cases out = new Cases();
        Case cur = null;
        int n = 0;
        for (String raw : text.split("\\R", -1)) {
            n++;
            String line = raw.strip();
            if (line.isEmpty()) { cur = null; continue; }
            if (line.startsWith("#")) {
                Matcher m = META.matcher(line);
                if (m.matches()) out.meta.put(m.group(1), m.group(2));
                continue;
            }
            if (cur == null) out.cases.add(cur = new Case(n));
            if (line.startsWith("=>")) cur.expected.add(line.substring(2).trim());
            else cur.inputs.add(arg(line));
        }
        out.cases.removeIf(c -> c.inputs.isEmpty() && c.expected.isEmpty());
        return out;
    }

    static Arg arg(String s) {
        Matcher m = NAMED.matcher(s);
        return m.matches() ? new Arg(m.group(1), m.group(2)) : new Arg(null, s);
    }

    /** Splits "nums = [1,2], target = 3" on commas that sit outside brackets/quotes and precede "name =". */
    static List<Arg> split(String s) {
        List<Arg> out = new ArrayList<>();
        int depth = 0, start = 0;
        char quote = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == '\\') i++;
                else if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') quote = c;
            else if (c == '[' || c == '{') depth++;
            else if (c == ']' || c == '}') depth--;
            else if (c == ',' && depth == 0 && NAMED.matcher(s.substring(i + 1)).matches()) {
                out.add(arg(s.substring(start, i)));
                start = i + 1;
            }
        }
        out.add(arg(s.substring(start)));
        return out;
    }
}
