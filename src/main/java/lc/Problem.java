package lc;

import java.util.*;
import java.util.regex.*;

/** A LeetCode question: statement, Java stub and examples, built from pasted text or an API response. */
final class Problem {
    static final class Example {
        final List<Cases.Arg> inputs;
        final String output;
        Example(List<Cases.Arg> inputs, String output) { this.inputs = inputs; this.output = output; }
        boolean usable() { return !inputs.isEmpty() && inputs.stream().allMatch(a -> Json.valid(a.value)); }
    }

    private static final Pattern CLASS = Pattern.compile("(?m)^[ \\t]*(?:public\\s+)?class\\s+(\\w+)([^{\\n]*)\\{");
    private static final Pattern METHOD = Pattern.compile("(?m)^\\s*public\\s+(?:static\\s+)?[\\w<>\\[\\], ]+?\\s+(\\w+)\\s*\\(");
    private static final Pattern EXAMPLE = Pattern.compile(
        "(?ms)^\\s*Input\\s*:?\\s*(.+?)\\s*^\\s*Output\\s*:?\\s*(.+?)\\s*(?=^\\s*(?:Explanation|Example|Constraints|Note|Input|Follow)|\\n\\s*\\n|\\z)");

    int number;
    String title = "", slug = "", difficulty = "", statement = "", stub = "";
    List<Example> examples = new ArrayList<>();

    static Problem fromText(String text) {
        Problem p = new Problem();
        text = clean(text);
        Matcher c = CLASS.matcher(text);
        if (!c.find()) throw new IllegalArgumentException(
            "No Java class found. Include LeetCode's Java code stub (class Solution { ... }) in the text.");
        int end = c.end(), depth = 1;
        while (end < text.length() && depth > 0) {
            char ch = text.charAt(end++);
            if (ch == '{') depth++;
            else if (ch == '}') depth--;
        }
        p.stub = text.substring(c.start(), end).strip();
        // Drops the commented-out ListNode/TreeNode definition that sits just above the stub.
        String before = text.substring(0, c.start()).replaceFirst("(?s)/\\*\\*(?:(?!\\*/).)*\\*/\\s*\\z", "");
        p.statement = (before.strip() + "\n\n" + text.substring(end).strip()).strip();
        Matcher t = Pattern.compile("(?m)^\\s*(\\d+)\\.\\s+(\\S.*?)\\s*$").matcher(p.statement);
        if (t.find()) {
            p.number = Integer.parseInt(t.group(1));
            p.title = t.group(2);
        } else p.title = p.statement.lines().map(String::strip).filter(s -> !s.isEmpty()).findFirst().orElse(p.methodName());
        p.slug = slugify(p.title);
        p.examples = examples(p.statement);
        return p;
    }

    static List<Example> examples(String statement) {
        List<Example> out = new ArrayList<>();
        Matcher m = EXAMPLE.matcher(statement);
        while (m.find()) {
            String in = m.group(1).strip(), result = m.group(2).replaceAll("\\s*\\n\\s*", " ").strip();
            List<Cases.Arg> args = new ArrayList<>();
            if (in.matches("(?s)[A-Za-z_]\\w*\\s*=.*")) args = Cases.split(in.replaceAll("\\s*\\n\\s*", " "));
            else for (String line : in.split("\\n")) if (!line.isBlank()) args.add(Cases.arg(line.strip()));
            out.add(new Example(args, result));
        }
        return out;
    }

    String className() {
        Matcher m = CLASS.matcher(stub);
        return m.find() ? m.group(1) : "Solution";
    }

    String methodName() {
        Matcher m = METHOD.matcher(stub);
        return m.find() ? m.group(1) : "solve";
    }

    String dir() {
        String s = slug.replace('-', '_');
        return (number > 0 ? String.format("p%04d_", number) : "p_") + s;
    }

    /** Things the runner can't build on its own, so the person knows before they start. */
    List<String> warnings() {
        List<String> out = new ArrayList<>();
        Matcher c = CLASS.matcher(stub);
        String ext = c.find() ? c.group(2).strip() : "";
        if (!ext.isEmpty()) out.add("This problem relies on LeetCode's own base class (" + ext + "); add a stand-in to Solution.java.");
        if (stub.matches("(?s).*\\bNode\\b.*")) out.add("The Node type isn't supported by the runner; you'll need your own main to test this one.");
        if (examples.isEmpty()) out.add("No examples were found; add cases to cases.txt by hand.");
        if (statement.matches("(?is).*(any valid answer|multiple (?:valid )?(?:answers|solutions)|return any).*"))
            out.add("Several answers may be valid. Extra '=>' lines in cases.txt list alternatives.");
        return out;
    }

    // ---------- generated files ----------

    String solutionFile() {
        Matcher c = CLASS.matcher(stub);
        int at = c.find() ? c.start() : 0;
        String code = stub.substring(at).replaceFirst("^\\s*public\\s+class", "class")
            .replaceAll("\\)\\s*\\{\\s*\\}", ") {\n        throw new UnsupportedOperationException(\"TODO\");\n    }");
        return "package problems." + dir() + ";\n\n"
            + "import java.util.*;\nimport java.util.function.*;\nimport java.util.stream.*;\nimport lc.structures.*;\n\n"
            + "// " + heading() + "\n"
            + "// Everything below this line can be pasted into LeetCode.\n\n"
            + stub.substring(0, at) + code + "\n";
    }

    String runFile() {
        return "package problems." + dir() + ";\n\n"
            + "/** Run or debug this from an IDE. On the command line: ./lc test " + slug + " */\n"
            + "public class Run {\n    public static void main(String[] args) throws Exception {\n"
            + "        lc.Harness.main(Run.class);\n    }\n}\n";
    }

    String statementFile() {
        return heading() + (difficulty.isEmpty() ? "" : "  [" + difficulty + "]") + "\n\n" + statement + "\n";
    }

    String casesFile() {
        StringBuilder b = new StringBuilder("# " + heading() + "\n# One case per block; blank line between blocks. '=>' is the expected output.\n");
        b.append("# class: ").append(className()).append('\n');
        if (className().equals("Solution")) b.append("# method: ").append(methodName()).append('\n');
        b.append("# compare: ").append(statement.matches("(?is).*\\bany order\\b.*") ? "unordered" : "exact")
            .append("\n#   (exact, unordered = outer list in any order, unordered-deep = every level)\n");
        for (Example e : examples) {
            b.append('\n');
            boolean ok = e.usable();
            for (Cases.Arg a : e.inputs) b.append(ok ? "" : "# TODO fix input: ").append(a).append('\n');
            if (e.output.isEmpty()) continue;
            boolean valid = ok && Cases.split(e.output).stream().allMatch(a -> Json.valid(a.value));
            b.append(valid ? "=> " : "# TODO write as a value: => ").append(e.output).append('\n');
        }
        return b.toString();
    }

    private String heading() { return (number > 0 ? number + ". " : "") + title; }

    // ---------- text helpers ----------

    static String slugify(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("['\u2019]", "").replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    static String clean(String s) {
        return s.replace("\r\n", "\n").replace('\u00a0', ' ').replaceAll("[\u200b\ufeff]", "")
            .replace('\u201c', '"').replace('\u201d', '"').replace('\u2019', '\'');
    }

    static String htmlToText(String html) {
        String s = html.replaceAll("(?i)<sup>(.*?)</sup>", "^$1").replaceAll("(?i)<sub>(.*?)</sub>", "_$1")
            .replaceAll("(?i)<img[^>]*src=\"([^\"]*)\"[^>]*>", "[image: $1]")
            .replaceAll("(?i)<li[^>]*>", "- ").replaceAll("(?i)<br\\s*/?>|</li>|</div>", "\n")
            .replaceAll("(?i)</p>|</pre>|</ul>|</ol>", "\n\n").replaceAll("<[^>]+>", "");
        Matcher m = Pattern.compile("&#(x?)([0-9a-fA-F]+);").matcher(s);
        s = m.replaceAll(r -> Matcher.quoteReplacement(
            Character.toString(Integer.parseInt(r.group(2), r.group(1).isEmpty() ? 10 : 16))));
        s = s.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
            .replace("&le;", "<=").replace("&ge;", ">=").replace("&minus;", "-").replace("&times;", "x")
            .replace("&rarr;", "->").replace("&ldquo;", "\"").replace("&rdquo;", "\"").replace("&rsquo;", "'")
            .replace("&amp;", "&");
        return clean(s).replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").strip();
    }
}
