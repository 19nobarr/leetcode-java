package lc;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import javax.tools.*;

/** Command line: new, test, list. */
public final class Main {
    private static final String USAGE = String.join("\n",
        "Usage:",
        "  ./lc new <url | slug | title>   fetch a question from LeetCode",
        "  ./lc new <file.txt>             import pasted text (statement + Java stub)",
        "  ./lc new -                      same, from standard input",
        "  ./lc test [name | number]       run a problem's cases (default: last one edited)",
        "  ./lc list                       list problems");

    public static void main(String[] args) throws Exception {
        int code;
        try {
            code = dispatch(args);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println(e.getMessage());
            code = 2;
        }
        System.exit(code);
    }

    private static int dispatch(String[] args) throws Exception {
        String rest = args.length < 2 ? "" : String.join(" ", Arrays.copyOfRange(args, 1, args.length)).strip();
        switch (args.length == 0 ? "help" : args[0]) {
            case "new":
                if (rest.isEmpty()) break;
                create(load(rest));
                return 0;
            case "test":
                return test(rest) ? 0 : 1;
            case "list":
                for (Path p : problems()) System.out.println(p.getFileName());
                return 0;
            case "help": case "-h": case "--help":
                System.out.println(USAGE);
                return 0;
            default:
        }
        System.err.println(USAGE);
        return 2;
    }

    private static Problem load(String what) throws Exception {
        if (what.equals("-")) return Problem.fromText(new String(System.in.readAllBytes(), StandardCharsets.UTF_8));
        Matcher url = Pattern.compile("leetcode\\.(?:com|cn)/problems/([a-z0-9-]+)").matcher(what);
        if (url.find()) return LeetCode.fetch(url.group(1));
        if (what.contains("://")) throw new IllegalArgumentException("Not a LeetCode problem URL: " + what);
        if (new File(what).isFile()) return Problem.fromText(Files.readString(Path.of(what)));
        if (what.matches(".*(\\.\\w{1,4}|[/\\\\].*)")) throw new IllegalArgumentException("No such file: " + what);
        if (what.matches("\\d+")) throw new IllegalArgumentException("Use the problem's title or URL rather than its number.");
        return LeetCode.fetch(Problem.slugify(what));
    }

    private static Path problemsDir() { return Harness.root().resolve("src/main/java/problems"); }

    private static void create(Problem p) throws IOException {
        Path dir = problemsDir().resolve(p.dir());
        if (Files.exists(dir)) throw new IllegalStateException(p.dir() + " already exists; delete the folder to import it again.");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("Solution.java"), p.solutionFile());
        Files.writeString(dir.resolve("Run.java"), p.runFile());
        Files.writeString(dir.resolve("cases.txt"), p.casesFile());
        Files.writeString(dir.resolve("problem.txt"), p.statementFile());
        System.out.println("Created " + Harness.root().relativize(dir) + " with " + p.examples.size() + " example case(s)");
        for (String w : p.warnings()) System.out.println("Note: " + w);
        if (p.casesFile().contains("# TODO")) System.out.println("Note: some examples need fixing by hand; look for TODO in cases.txt.");
        System.out.println("Solve Solution.java, then run: ./lc test " + p.slug);
    }

    private static List<Path> problems() throws IOException {
        if (!Files.isDirectory(problemsDir())) return List.of();
        try (Stream<Path> s = Files.list(problemsDir())) {
            return s.filter(d -> Files.exists(d.resolve("Solution.java"))).sorted().collect(Collectors.toList());
        }
    }

    private static Path find(String query) throws IOException {
        List<Path> all = problems();
        if (all.isEmpty()) throw new IllegalStateException("No problems yet. Start with ./lc new two-sum");
        if (query.isEmpty()) return Collections.max(all, Comparator.comparingLong(
            d -> Math.max(d.resolve("Solution.java").toFile().lastModified(), d.resolve("cases.txt").toFile().lastModified())));
        String q = Problem.slugify(query).replace('-', '_');
        List<Path> hits = new ArrayList<>();
        for (Path d : all) {
            String name = d.getFileName().toString(), slug = name.replaceFirst("^p\\d*_", "");
            if (name.equals(q) || slug.equals(q) || q.matches("\\d{1,9}") && name.startsWith(String.format("p%04d_", Integer.parseInt(q)))) return d;
            if (slug.contains(q)) hits.add(d);
        }
        if (hits.size() == 1) return hits.get(0);
        throw new IllegalArgumentException(hits.isEmpty() ? "No problem matches '" + query + "'. See ./lc list"
            : "'" + query + "' matches several: " + hits.stream().map(h -> h.getFileName().toString()).collect(Collectors.joining(", ")));
    }

    private static boolean test(String query) throws Exception {
        Path dir = find(query);
        String name = dir.getFileName().toString();
        System.out.println(name);
        Path out = Harness.root().resolve("build/problems").resolve(name);
        if (Files.exists(out)) try (Stream<Path> s = Files.walk(out)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) Files.delete(p);
        }
        Files.createDirectories(out);
        // Only this problem is compiled, so an unfinished one elsewhere can't get in the way.
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        if (javac == null) throw new IllegalStateException("A JDK is required (this is only a JRE).");
        List<String> opts = new ArrayList<>(List.of("-encoding", "UTF-8", "-parameters", "-g", "-proc:none", "-nowarn",
            "-d", out.toString(), "-cp", System.getProperty("java.class.path")));
        try (Stream<Path> s = Files.list(dir)) {
            s.map(Path::toString).filter(f -> f.endsWith(".java")).forEach(opts::add);
        }
        if (javac.run(null, null, null, opts.toArray(new String[0])) != 0) return false;
        try (URLClassLoader loader = new URLClassLoader(new URL[] {out.toUri().toURL()}, Main.class.getClassLoader())) {
            return Harness.run(loader, "problems." + name);
        }
    }
}
