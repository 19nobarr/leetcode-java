package lc;

import java.io.IOException;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import lc.structures.*;

/** Runs a problem's solution against its cases.txt. */
public final class Harness {
    private static final boolean COLOR = System.console() != null && System.getenv("NO_COLOR") == null;

    private final Class<?> type;
    private final Cases cases;
    private final Values.Compare compare;
    private final long timeoutMs;

    Harness(Class<?> type, Cases cases) {
        this.type = type;
        this.cases = cases;
        String mode = cases.meta.getOrDefault("compare", "exact");
        try {
            compare = Values.Compare.valueOf(mode.toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown compare mode '" + mode + "' (use exact, unordered or unordered-deep)");
        }
        timeoutMs = Long.parseLong(cases.meta.getOrDefault("timeout", "5000"));
    }

    /** Entry point for the generated Run.java files, so a problem can be run or debugged from an IDE. */
    public static void main(Class<?> anchor) throws Exception {
        System.exit(run(anchor.getClassLoader(), anchor.getPackageName()) ? 0 : 1);
    }

    static Path root() { return Path.of(System.getProperty("lc.root", ".")).toAbsolutePath().normalize(); }

    static boolean run(ClassLoader loader, String pkg) throws IOException, ClassNotFoundException {
        Path file = root().resolve("src/main/java").resolve(pkg.replace('.', '/')).resolve("cases.txt");
        Cases cases = Cases.parse(Files.readString(file));
        Class<?> type = Class.forName(pkg + "." + cases.meta.getOrDefault("class", "Solution"), true, loader);
        return new Harness(type, cases).runAll();
    }

    static final class Result {
        enum Status { PASS, FAIL, ERROR, TIMEOUT, SHOWN }
        Status status;
        String got = "";
        Throwable error;
        double ms;
    }

    /** Returns true when nothing failed. */
    boolean runAll() {
        int bad = 0, shown = 0, i = 0;
        if (cases.cases.isEmpty()) {
            System.out.println("No cases yet: add some to cases.txt.");
            return false;
        }
        for (Cases.Case c : cases.cases) {
            Result r = runCase(c);
            i++;
            boolean ok = r.status == Result.Status.PASS, show = r.status == Result.Status.SHOWN;
            if (show) shown++; else if (!ok) bad++;
            System.out.printf(Locale.ROOT, "%s  case %d  (%.2f ms)%n",
                paint(show ? "33" : ok ? "32" : "31", String.format("%-7s", r.status)), i, r.ms);
            if (ok) continue;
            for (Cases.Arg a : c.inputs) System.out.println("    input     " + cut(a.toString()));
            for (String e : c.expected) System.out.println("    expected  " + cut(e));
            if (r.error != null) printError(r.error);
            else if (r.status == Result.Status.TIMEOUT) System.out.println("    no result after " + timeoutMs + " ms");
            else System.out.println("    got       " + cut(r.got));
        }
        int total = cases.cases.size();
        System.out.println();
        System.out.println(paint(bad == 0 ? "32" : "31", (total - bad - shown) + "/" + (total - shown) + " passed")
            + (shown > 0 ? ", " + shown + " without an expected value" : ""));
        return bad == 0;
    }

    Result runCase(Cases.Case c) {
        Result r = new Result();
        Result live = new Result(); // written by the worker; ignored if it outlives the timeout
        Thread t = new Thread(null, () -> {
            try {
                evaluate(c, live);
            } catch (InvocationTargetException e) {
                live.status = Result.Status.ERROR;
                live.error = e.getCause();
            } catch (Throwable e) {
                live.status = Result.Status.ERROR;
                live.error = e;
            }
        }, "solution", 64L << 20);
        t.setDaemon(true);
        t.start();
        try { t.join(timeoutMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        if (!t.isAlive()) return live;
        t.interrupt();
        r.status = Result.Status.TIMEOUT;
        r.ms = timeoutMs;
        return r;
    }

    private void evaluate(Cases.Case c, Result r) throws Exception {
        List<Object> in = new ArrayList<>();
        for (Cases.Arg a : c.inputs) in.add(Json.parse(a.value));

        if (!in.isEmpty() && in.get(0) instanceof List && !((List<?>) in.get(0)).isEmpty()
            && type.getSimpleName().equals(((List<?>) in.get(0)).get(0))) {
            Object got = design(in, r);
            r.got = Json.write(got);
            verdict(c, r, want -> Values.matches(Json.parse(want), got, compare));
            return;
        }

        Method m = method();
        Object[] args = arguments(m, c, in);
        Constructor<?> ctor = type.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object target = ctor.newInstance();
        long start = System.nanoTime();
        Object ret;
        try { ret = m.invoke(target, args); } finally { r.ms = (System.nanoTime() - start) / 1e6; }

        Type[] types = m.getGenericParameterTypes();
        boolean isVoid = m.getReturnType() == void.class;
        // A void method is judged by what it did to its first argument.
        Object got = isVoid && args.length > 0 ? Values.toJson(args[0], types[0]) : Values.toJson(ret, m.getGenericReturnType());
        r.got = Json.write(got);
        int mutated = mutatedParam(m, c);
        Object after = mutated < 0 ? null : Values.toJson(args[mutated], types[mutated]);
        if (mutated >= 0) r.got += ", " + Cases.split(c.expected.get(0)).get(1).name + " = " + Json.write(after);

        verdict(c, r, want -> {
            List<Cases.Arg> parts = Cases.split(want);
            if (!Values.matches(Json.parse(parts.get(0).value), got, compare)) return false;
            return parts.size() < 2 || Values.matches(Json.parse(parts.get(1).value), after, compare);
        });
    }

    private static void verdict(Cases.Case c, Result r, java.util.function.Predicate<String> ok) {
        r.status = c.expected.isEmpty() ? Result.Status.SHOWN
            : c.expected.stream().anyMatch(ok) ? Result.Status.PASS : Result.Status.FAIL;
    }

    /** For outputs like "2, nums = [1,2,_]": the index of the parameter to inspect afterwards, or -1. */
    private static int mutatedParam(Method m, Cases.Case c) {
        if (c.expected.isEmpty()) return -1;
        List<Cases.Arg> parts = Cases.split(c.expected.get(0));
        if (parts.size() < 2) return -1;
        Parameter[] ps = m.getParameters();
        for (int i = 0; i < ps.length; i++) if (ps[i].getName().equals(parts.get(1).name)) return i;
        for (int i = 0; i < ps.length; i++) if (ps[i].getType().isArray()) return i;
        return -1;
    }

    private Method method() {
        String name = cases.meta.get("method");
        List<Method> found = new ArrayList<>();
        for (Method m : type.getDeclaredMethods()) {
            if (m.isSynthetic()) continue;
            if (name == null ? Modifier.isPublic(m.getModifiers()) : m.getName().equals(name)) found.add(m);
        }
        if (found.size() > 1) found.removeIf(m -> !Modifier.isPublic(m.getModifiers()));
        if (found.size() != 1) throw new IllegalArgumentException(found.isEmpty()
            ? "No " + (name == null ? "public method" : "method " + name) + " in " + type.getSimpleName()
            : "Several candidate methods; add '# method: name' to cases.txt");
        found.get(0).setAccessible(true);
        return found.get(0);
    }

    private static Object[] arguments(Method m, Cases.Case c, List<Object> in) {
        Parameter[] ps = m.getParameters();
        Type[] types = m.getGenericParameterTypes();
        if (in.size() < ps.length)
            throw new IllegalArgumentException(m.getName() + " takes " + ps.length + " arguments but the case has " + in.size());
        Object[] args = new Object[ps.length];
        TreeNode tree = null;
        for (int i = 0; i < ps.length; i++) {
            int from = i;
            if (in.size() > ps.length && ps[i].isNamePresent()) {
                from = named(c, ps[i].getName());
                if (from < 0) throw new IllegalArgumentException("The case has more inputs than " + m.getName()
                    + " takes, and none is called '" + ps[i].getName() + "'. LeetCode builds this input specially.");
            }
            Object v = in.get(from);
            // e.g. lowestCommonAncestor(root, p, q), where p and q are given as values.
            if (ps[i].getType() == TreeNode.class && v instanceof Long && tree != null) args[i] = Values.find(tree, (Long) v);
            else args[i] = Values.toJava(v, types[i]);
            if (tree == null && args[i] instanceof TreeNode) tree = (TreeNode) args[i];
        }
        int pos = named(c, "pos");
        if (in.size() > ps.length && pos >= 0 && args.length > 0 && args[0] instanceof ListNode && in.get(pos) instanceof Long)
            Values.makeCycle((ListNode) args[0], (Long) in.get(pos));
        return args;
    }

    private static int named(Cases.Case c, String name) {
        for (int i = 0; i < c.inputs.size(); i++) if (name.equals(c.inputs.get(i).name)) return i;
        return -1;
    }

    /** Design problems: ["LRUCache","put","get"] with [[2],[1,1],[1]]. */
    private Object design(List<Object> in, Result r) throws Exception {
        if (in.size() != 2 || !(in.get(1) instanceof List) || ((List<?>) in.get(0)).size() != ((List<?>) in.get(1)).size())
            throw new IllegalArgumentException("Design cases need two lists of equal length: operations and arguments");
        List<?> ops = (List<?>) in.get(0), argLists = (List<?>) in.get(1);
        List<Object> out = new ArrayList<>();
        Object target = null;
        long spent = 0;
        try {
            for (int i = 0; i < ops.size(); i++) {
                String op = (String) ops.get(i);
                List<?> given = (List<?>) argLists.get(i);
                Executable e = null;
                for (Executable x : i == 0 ? type.getDeclaredConstructors() : (Executable[]) type.getDeclaredMethods())
                    if (!x.isSynthetic() && x.getParameterCount() == given.size() && (i == 0 || x.getName().equals(op))) e = x;
                if (e == null) throw new IllegalArgumentException("No " + op + " taking " + given.size() + " arguments");
                e.setAccessible(true);
                Object[] args = new Object[given.size()];
                for (int j = 0; j < args.length; j++) args[j] = Values.toJava(given.get(j), e.getGenericParameterTypes()[j]);
                long start = System.nanoTime();
                try {
                    if (i == 0) {
                        target = ((Constructor<?>) e).newInstance(args);
                        out.add(null);
                    } else {
                        Object ret = ((Method) e).invoke(target, args);
                        out.add(((Method) e).getReturnType() == void.class ? null : Values.toJson(ret, ((Method) e).getGenericReturnType()));
                    }
                } finally { spent += System.nanoTime() - start; }
            }
        } finally { r.ms = spent / 1e6; }
        return out;
    }

    private void printError(Throwable e) {
        System.out.println("    error     " + e);
        int n = 0;
        for (StackTraceElement f : e.getStackTrace())
            if (f.getClassName().startsWith(type.getPackageName() + ".") && n++ < 6) System.out.println("              at " + f);
    }

    private static String cut(String s) { return s.length() <= 500 ? s : s.substring(0, 500) + "... (" + s.length() + " chars)"; }

    private static String paint(String code, String s) { return COLOR ? "\u001b[" + code + "m" + s + "\u001b[0m" : s; }
}
