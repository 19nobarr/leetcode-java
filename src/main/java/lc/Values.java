package lc;

import java.lang.reflect.*;
import java.util.*;
import lc.structures.*;

/** Converts between parsed JSON and the Java types used in LeetCode signatures, and compares results. */
final class Values {
    private Values() {}

    /** A ListNode/TreeNode flattened to values; lets comparison treat null, [] and "the node with value 3" properly. */
    static final class Nodes extends ArrayList<Object> {}

    // ---------- JSON -> Java ----------

    static Object toJava(Object v, Type type) {
        if (type instanceof ParameterizedType) {
            ParameterizedType p = (ParameterizedType) type;
            Class<?> raw = (Class<?>) p.getRawType();
            if (raw.isAssignableFrom(ArrayList.class)) {
                if (v == null) return null;
                List<Object> out = new ArrayList<>();
                for (Object o : list(v, type)) out.add(toJava(o, p.getActualTypeArguments()[0]));
                return out;
            }
            throw unsupported(type);
        }
        if (type instanceof GenericArrayType) {
            Type et = ((GenericArrayType) type).getGenericComponentType();
            return array(v, et, (Class<?>) ((ParameterizedType) et).getRawType());
        }
        if (!(type instanceof Class)) throw unsupported(type);
        Class<?> c = (Class<?>) type;
        if (c == ListNode.class) return listNode(v);
        if (c == TreeNode.class) return treeNode(v);
        if (v == null) {
            if (c.isPrimitive()) throw mismatch(v, type);
            return null;
        }
        if (c.isArray()) return array(v, c.getComponentType(), c.getComponentType());
        if (c == Object.class) return v;
        if (c == String.class && v instanceof String) return v;
        if ((c == boolean.class || c == Boolean.class) && v instanceof Boolean) return v;
        if ((c == char.class || c == Character.class) && v instanceof String && ((String) v).length() == 1)
            return ((String) v).charAt(0);
        if (v instanceof Number) {
            if (c == double.class || c == Double.class) return ((Number) v).doubleValue();
            if (c == float.class || c == Float.class) return ((Number) v).floatValue();
        }
        if (v instanceof Long) {
            long n = (Long) v;
            if (c == int.class || c == Integer.class) return Math.toIntExact(n);
            if (c == long.class || c == Long.class) return n;
            if (c == short.class || c == Short.class) return (short) n;
            if (c == byte.class || c == Byte.class) return (byte) n;
        }
        if (c.getName().startsWith("java.lang.") || c.isPrimitive()) throw mismatch(v, type);
        throw unsupported(type);
    }

    private static Object array(Object v, Type elementType, Class<?> elementClass) {
        if (v == null) return null;
        List<?> in = list(v, elementType);
        Object out = Array.newInstance(elementClass, in.size());
        for (int i = 0; i < in.size(); i++) Array.set(out, i, toJava(in.get(i), elementType));
        return out;
    }

    private static List<?> list(Object v, Type type) {
        if (v instanceof List) return (List<?>) v;
        throw mismatch(v, type);
    }

    private static IllegalArgumentException mismatch(Object v, Type t) {
        return new IllegalArgumentException("Can't use " + Json.write(v) + " as " + t.getTypeName());
    }

    private static IllegalArgumentException unsupported(Type t) {
        return new IllegalArgumentException("Parameter type " + t.getTypeName() + " isn't supported by the harness");
    }

    private static ListNode listNode(Object v) {
        if (v == null) return null;
        ListNode dummy = new ListNode(), tail = dummy;
        for (Object o : list(v, ListNode.class)) tail = tail.next = new ListNode((int) toJava(o, int.class));
        return dummy.next;
    }

    /** Points the last node at index pos, as in the linked-list-cycle problems. */
    static void makeCycle(ListNode head, long pos) {
        if (head == null || pos < 0) return;
        ListNode target = null, node = head;
        for (long i = 0; ; i++) {
            if (i == pos) target = node;
            if (node.next == null) break;
            node = node.next;
        }
        node.next = target;
    }

    private static TreeNode treeNode(Object v) {
        if (v == null) return null;
        Iterator<?> it = list(v, TreeNode.class).iterator();
        if (!it.hasNext()) return null;
        Object first = it.next();
        if (first == null) return null;
        TreeNode root = new TreeNode((int) toJava(first, int.class));
        Queue<TreeNode> queue = new ArrayDeque<>(List.of(root));
        while (it.hasNext()) {
            TreeNode parent = queue.poll();
            if (parent == null) throw new IllegalArgumentException("Not a valid level-order tree: " + Json.write(v));
            Object l = it.next();
            if (l != null) queue.add(parent.left = new TreeNode((int) toJava(l, int.class)));
            Object r = it.hasNext() ? it.next() : null;
            if (r != null) queue.add(parent.right = new TreeNode((int) toJava(r, int.class)));
        }
        return root;
    }

    static TreeNode find(TreeNode root, long val) {
        Deque<TreeNode> stack = new ArrayDeque<>();
        if (root != null) stack.push(root);
        while (!stack.isEmpty()) {
            TreeNode n = stack.pop();
            if (n.val == val) return n;
            if (n.right != null) stack.push(n.right);
            if (n.left != null) stack.push(n.left);
        }
        throw new IllegalArgumentException("No node with value " + val + " in the tree");
    }

    // ---------- Java -> JSON ----------

    static Object toJson(Object v, Type type) {
        if (type == ListNode.class || v instanceof ListNode) {
            Nodes out = new Nodes();
            Set<ListNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            for (ListNode n = (ListNode) v; n != null; n = n.next) {
                if (!seen.add(n)) { out.add("...cycle back to " + n.val); break; }
                out.add((long) n.val);
            }
            return out;
        }
        if (type == TreeNode.class || v instanceof TreeNode) {
            Nodes out = new Nodes();
            Set<TreeNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            Queue<TreeNode> queue = new LinkedList<>();
            if (v != null) queue.add((TreeNode) v);
            while (!queue.isEmpty()) {
                TreeNode n = queue.poll();
                if (n == null) { out.add(null); continue; }
                if (!seen.add(n)) { out.add("...node " + n.val + " appears twice"); break; }
                out.add((long) n.val);
                queue.add(n.left);
                queue.add(n.right);
            }
            trim(out);
            return out;
        }
        if (v == null) return null;
        if (v.getClass().isArray()) {
            List<Object> out = new ArrayList<>();
            Class<?> c = v.getClass().getComponentType();
            for (int i = 0; i < Array.getLength(v); i++) out.add(toJson(Array.get(v, i), c));
            return out;
        }
        if (v instanceof Collection) {
            Type et = type instanceof ParameterizedType ? ((ParameterizedType) type).getActualTypeArguments()[0] : Object.class;
            List<Object> out = new ArrayList<>();
            for (Object o : (Collection<?>) v) out.add(toJson(o, et));
            return out;
        }
        if (v instanceof Double || v instanceof Float) return ((Number) v).doubleValue();
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof Boolean) return v;
        return v.toString();
    }

    private static List<Object> trim(List<Object> l) {
        while (!l.isEmpty() && l.get(l.size() - 1) == null) l.remove(l.size() - 1);
        return l;
    }

    // ---------- comparison ----------

    enum Compare { EXACT, UNORDERED, UNORDERED_DEEP }

    static boolean matches(Object want, Object got, Compare mode) {
        if (want == Json.ANY) return true;
        if (got instanceof Nodes) {
            Nodes nodes = (Nodes) got;
            if (want == null) return nodes.isEmpty();
            if (want instanceof Number) return !nodes.isEmpty() && matches(want, nodes.get(0), Compare.EXACT);
            return want instanceof List && ordered(trim(new ArrayList<>((List<?>) want)), nodes, Compare.EXACT);
        }
        if (want == null || got == null) return want == got;
        if (want instanceof Number && got instanceof Number) {
            if (want instanceof Long && got instanceof Long) return want.equals(got);
            double a = ((Number) want).doubleValue(), b = ((Number) got).doubleValue();
            return a == b || Math.abs(a - b) <= 1e-5 * Math.max(1, Math.abs(a));
        }
        if (want instanceof List && got instanceof List) {
            List<?> w = (List<?>) want, g = (List<?>) got;
            if (mode == Compare.EXACT) return ordered(w, g, mode);
            return unordered(w, g, mode == Compare.UNORDERED ? Compare.EXACT : mode);
        }
        return want.equals(got);
    }

    private static boolean ordered(List<?> want, List<?> got, Compare inner) {
        if (want.size() != got.size()) return false;
        for (int i = 0; i < want.size(); i++) if (!matches(want.get(i), got.get(i), inner)) return false;
        return true;
    }

    private static boolean unordered(List<?> want, List<?> got, Compare inner) {
        if (want.size() != got.size()) return false;
        // "_" only ever trails (in-place problems): the first k items count, the rest are ignored.
        int k = want.size();
        while (k > 0 && want.get(k - 1) == Json.ANY) k--;
        List<Object> left = new LinkedList<>(got.subList(0, k));
        outer:
        for (Object w : want.subList(0, k)) {
            for (Iterator<Object> it = left.iterator(); it.hasNext(); )
                if (matches(w, it.next(), inner)) { it.remove(); continue outer; }
            return false;
        }
        return true;
    }
}
