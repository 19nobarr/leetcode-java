package lc;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import lc.structures.*;
import org.junit.jupiter.api.Test;

class HarnessTest {
    private static String run(Class<?> type, String cases) {
        Cases parsed = Cases.parse(cases);
        Harness h = new Harness(type, parsed);
        List<String> out = new ArrayList<>();
        for (Cases.Case c : parsed.cases) out.add(h.runCase(c).status.toString());
        return String.join(" ", out);
    }

    static class Dedupe {
        public int removeDuplicates(int[] nums) {
            int k = 0;
            for (int n : nums) if (k == 0 || nums[k - 1] != n) nums[k++] = n;
            return k;
        }
    }

    @Test void inPlaceWithReturnValue() {
        assertEquals("PASS FAIL FAIL", run(Dedupe.class,
            "nums = [1,1,2]\n=> 2, nums = [1,2,_]\n\nnums = [1,1,2]\n=> 2, nums = [1,3,_]\n\n[1,1,2]\n=> 3"));
        assertEquals("PASS FAIL", run(Dedupe.class,
            "# compare: unordered\nnums = [1,1,2]\n=> 2, nums = [2,1,_]\n\nnums = [1,1,2]\n=> 2, nums = [2,2,_]"));
    }

    static class SortVoid { public void sort(int[] a) { Arrays.sort(a); } }

    @Test void voidMethodIsJudgedByFirstArgument() {
        assertEquals("PASS FAIL SHOWN", run(SortVoid.class, "[2,0,1]\n=> [0,1,2]\n\n[2,0,1]\n=> [2,0,1]\n\n[3,1]"));
    }

    static class Reverse {
        public ListNode reverse(ListNode head) {
            ListNode prev = null;
            while (head != null) { ListNode n = head.next; head.next = prev; prev = head; head = n; }
            return prev;
        }
    }

    static class Cycle {
        public boolean hasCycle(ListNode head) {
            Set<ListNode> seen = new HashSet<>();
            for (; head != null; head = head.next) if (!seen.add(head)) return true;
            return false;
        }
    }

    static class Echo { public ListNode echo(ListNode head) { return head; } }

    @Test void linkedLists() {
        assertEquals("PASS PASS", run(Reverse.class, "head = [1,2,3]\n=> [3,2,1]\n\nhead = []\n=> []"));
        assertEquals("PASS PASS", run(Cycle.class, "head = [3,2,0,-4]\npos = 1\n=> true\n\nhead = [1]\npos = -1\n=> false"));
        assertEquals("FAIL", run(Echo.class, "head = [1,2]\npos = 0\n=> [1,2]"));
    }

    static class Lca {
        public TreeNode lowestCommonAncestor(TreeNode root, TreeNode p, TreeNode q) {
            if (root == null || root == p || root == q) return root;
            TreeNode l = lowestCommonAncestor(root.left, p, q), r = lowestCommonAncestor(root.right, p, q);
            return l != null && r != null ? root : l != null ? l : r;
        }
    }

    static class Invert {
        public TreeNode invert(TreeNode n) { return n == null ? null : new TreeNode(n.val, invert(n.right), invert(n.left)); }
    }

    @Test void trees() {
        assertEquals("PASS PASS FAIL", run(Lca.class, "root = [3,5,1,6,2,0,8,null,null,7,4]\np = 5\nq = 1\n=> 3\n\n"
            + "root = [3,5,1,6,2,0,8,null,null,7,4]\np = 5\nq = 4\n=> 5\n\nroot = [2,1]\np = 2\nq = 1\n=> 1"));
        assertEquals("PASS PASS PASS", run(Invert.class, "[4,2,7,1,3,6,9]\n=> [4,7,2,9,6,3,1]\n\n[1,2]\n=> [1,null,2]\n\n[]\n=> []"));
    }

    static class LRUCache {
        private final LinkedHashMap<Integer, Integer> m;
        LRUCache(int cap) {
            m = new LinkedHashMap<>(16, .75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<Integer, Integer> e) { return size() > cap; }
            };
        }
        public int get(int k) { return m.getOrDefault(k, -1); }
        public void put(int k, int v) { m.put(k, v); }
    }

    @Test void designProblems() {
        String ops = "[\"LRUCache\",\"put\",\"put\",\"get\",\"put\",\"get\"]\n[[2],[1,1],[2,2],[1],[3,3],[2]]\n=> ";
        assertEquals("PASS FAIL", run(LRUCache.class, ops + "[null,null,null,1,null,-1]\n\n" + ops + "[null,null,null,1,null,2]"));
    }

    static class Subsets {
        public List<List<Integer>> pairs(int[] a) { return List.of(List.of(a[1], a[0]), List.of(a[0])); }
    }

    @Test void compareModesAndAlternatives() {
        String c = "[1,2]\n=> [[1],[1,2]]";
        assertEquals("FAIL", run(Subsets.class, c));
        assertEquals("FAIL", run(Subsets.class, "# compare: unordered\n" + c));
        assertEquals("PASS", run(Subsets.class, "# compare: unordered-deep\n" + c));
        assertEquals("PASS", run(Subsets.class, c + "\n=> [[2,1],[1]]"));
        assertThrows(IllegalArgumentException.class, () -> run(Subsets.class, "# compare: nope\n" + c));
    }

    static class Types {
        public double mix(char[][] g, List<List<String>> l, long n, String s, boolean b) {
            return g[1][0] - 'a' + l.get(0).size() + n + s.length() + (b ? 0.5 : 0);
        }
    }

    @Test void argumentTypes() {
        assertEquals("PASS ERROR", run(Types.class,
            "g = [[\"a\"],[\"c\"]]\nl = [[\"x\",\"y\"]]\nn = 3000000000\ns = \"a, b = \\\"[\"\nb = true\n=> 3000000012.50000\n\n[]\n=> 1"));
    }

    static class Bad {
        public int go(int n) { while (n == 0) Thread.onSpinWait(); return go(n + 1) + 1; }
    }

    @Test void timeoutsAndCrashesDontStopTheRun() {
        assertEquals("TIMEOUT ERROR ERROR", run(Bad.class, "# timeout: 2000\n0\n=> 1\n\n1\n=> 1\n\n\"x\"\n=> 1"));
    }

    // ---------- importer ----------

    @Test void parsesLeetCodeHtml() {
        String html = "<p>Use <code>nums</code>&nbsp;&lt; 10<sup>4</sup>. Return it in <strong>any order</strong>.</p>\n"
            + "<p><strong class=\"example\">Example 1:</strong></p>\n<pre>\n<strong>Input:</strong> nums = [2,7], s = &quot;a, b = c&quot;\n"
            + "<strong>Output:</strong> [0,1]\n<strong>Explanation:</strong> x\n</pre>\n"
            + "<div class=\"example-block\"><p><strong>Input:</strong> <span class=\"example-io\">nums = [1], s = &quot;&quot;</span></p>\n"
            + "<p><strong>Output:</strong> <span class=\"example-io\">[]</span></p>\n<p><strong>Explanation:</strong></p></div>";
        Map<String, Object> q = new HashMap<>();
        q.put("questionFrontendId", "7"); q.put("title", "Fake One"); q.put("difficulty", "Easy"); q.put("content", html);
        q.put("exampleTestcaseList", List.of("[2,7]\n\"a, b = c\"", "[1]\n\"\"", "[5]\n\"z\""));
        q.put("codeSnippets", List.of(Map.of("langSlug", "java", "code", "class Solution {\n    public int[] f(int[] nums, String s) {\n        \n    }\n}")));
        Problem p = LeetCode.parse(Json.write(Map.of("data", Map.of("question", q))), "fake-one");
        assertTrue(p.statement.contains("nums < 10^4"), p.statement);
        Cases c = Cases.parse(p.casesFile());
        assertEquals("unordered", c.meta.get("compare"));
        assertEquals("f", c.meta.get("method"));
        assertEquals(3, c.cases.size());
        assertEquals("[nums = [2,7], s = \"a, b = c\"]", c.cases.get(0).inputs.toString());
        assertEquals(List.of("[0,1]"), c.cases.get(0).expected);
        assertEquals(List.of("[]"), c.cases.get(1).expected);
        assertEquals("[[5], \"z\"]", c.cases.get(2).inputs.toString());
    }

    @Test void premiumAndMissingQuestionsAreExplained() {
        assertTrue(assertThrows(IllegalStateException.class, () -> LeetCode.parse(
            "{\"data\":{\"question\":{\"content\":null,\"isPaidOnly\":true}}}", "x")).getMessage().contains("Premium"));
        assertThrows(IllegalArgumentException.class, () -> LeetCode.parse("{\"data\":{\"question\":null}}", "x"));
    }

    @Test void parsesPastedDesignQuestion() {
        Problem p = Problem.fromText("12. My Stack\n\nExample 1:\n\nInput\n[\"MyStack\", \"push\"]\n[[], [1]]\nOutput\n[null, null]\n\n"
            + "Explanation\nblah\n\nConstraints:\n\n1 <= x\n\n/**\n * class TreeNode {\n *     TreeNode() {}\n * }\n */\n"
            + "class MyStack {\n\n    public MyStack() {\n        \n    }\n    \n    public void push(int x) {\n        \n    }\n}\n\n/**\n * Your MyStack object\n */");
        assertEquals("MyStack", p.className());
        assertEquals("p0012_my_stack", p.dir());
        Cases c = Cases.parse(p.casesFile());
        assertEquals(1, c.cases.size());
        assertEquals(2, c.cases.get(0).inputs.size());
        assertEquals(List.of("[null, null]"), c.cases.get(0).expected);
        assertEquals(2, p.solutionFile().split("TODO", -1).length - 1);
    }

    @Test void proseOutputBecomesTodo() {
        Problem p = Problem.fromText("1. C\nInput: head = [1,2], pos = 0\nOutput: tail connects to node index 0\n\nclass Solution {\n public int f(int[] head) {\n }\n}");
        assertTrue(p.casesFile().contains("# TODO write as a value: => tail connects"));
    }
}
