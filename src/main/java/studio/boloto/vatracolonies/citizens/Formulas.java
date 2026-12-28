package studio.boloto.vatracolonies.citizens;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.invoke.MethodHandles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.util.Mth;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Reads the movement of an animation pack (the OptiFine/EMF format: a list of "this = that formula") straight from its own file and works it out
 * for one body at a time. Every name has a place in an array of numbers; the caller fills in what is known about the body, runs it, and reads the
 * parts' new positions. Whatever can never change for citizens is worked out once, here, and the rest is turned into a class of its own, which
 * Java then runs about as fast as code written by hand.
 */
final class Formulas {
    private static final String FOLDER = "assets/minecraft/emf/cem/";
    private static final String SELF = Formulas.class.getName().replace('.', '/');
    private static final float PI = (float) Math.PI;

    /** The finished class: all formulas, one after the other. */
    interface Body { void run(float[] v); }

    /** One step of a formula: a number, a place in the array, "if", or one of the small sums at the bottom of this file. */
    private record Node(String op, Node[] of, int place, float value) {
        boolean fixed() { return op.equals("number"); }

        void needs(BitSet all) {
            if (place >= 0) all.set(place);
            for (Node each : of) each.needs(all);
        }

        int size() {
            int n = 1;
            for (Node each : of) n += each.size();
            return n;
        }

        /** Leaves this step's result on Java's stack. */
        void write(MethodVisitor m) {
            if (fixed()) m.visitLdcInsn(value);
            else if (place >= 0) {
                m.visitVarInsn(Opcodes.ALOAD, 0);
                m.visitLdcInsn(place);
                m.visitInsn(Opcodes.FALOAD);
            } else if (op.equals("if")) {
                Label other = new Label(), end = new Label();
                of[0].write(m);
                m.visitInsn(Opcodes.FCONST_0);
                m.visitInsn(Opcodes.FCMPL);
                m.visitJumpInsn(Opcodes.IFEQ, other);
                of[1].write(m);
                m.visitJumpInsn(Opcodes.GOTO, end);
                m.visitLabel(other);
                of[2].write(m);
                m.visitLabel(end);
            } else {
                for (Node each : of) each.write(m);
                m.visitMethodInsn(Opcodes.INVOKESTATIC, SELF, op, "(" + "F".repeat(of.length) + ")F", false);
            }
        }
    }

    private record Line(int place, Node node) {}

    private final Map<String, Integer> places = new HashMap<>();
    private final Map<String, Float> fixed = new HashMap<>();
    private final Set<String> written = new HashSet<>();
    private final Body body;
    private final int count;

    /** @param inputs names the caller fills in  @param fixed names that never change  @param results names the caller reads */
    Formulas(Path zip, String model, Set<String> inputs, Map<String, Float> fixed, Set<String> results) throws IOException, ReflectiveOperationException {
        List<Map.Entry<String, String>> all = new ArrayList<>();
        try (ZipFile file = new ZipFile(zip.toFile())) {
            for (JsonElement each : read(file, model).getAsJsonArray("models")) gather(file, each.getAsJsonObject(), all);
        }
        Map<String, Integer> times = new HashMap<>();
        for (var each : all) times.merge(each.getKey(), 1, Integer::sum);
        written.addAll(times.keySet());
        this.fixed.putAll(fixed);
        for (String each : inputs) place(each);
        for (String each : results) place(each);
        List<Line> made = new ArrayList<>();
        for (var each : all) {
            String name = each.getKey();
            if (fixed.containsKey(name)) continue;
            Node node = new Reader(each.getValue()).whole();
            if (node.fixed() && times.get(name) == 1 && !results.contains(name) && !places.containsKey(name)) this.fixed.put(name, node.value);
            else made.add(new Line(place(name), node));
        }
        // only what the results depend on, also by way of the picture before
        BitSet needed = new BitSet();
        for (String each : results) needed.set(places.get(each));
        for (int before = -1; before != needed.cardinality(); ) {
            before = needed.cardinality();
            for (Line line : made) if (needed.get(line.place)) line.node.needs(needed);
        }
        made.removeIf(line -> !needed.get(line.place));
        count = made.size();
        body = build(made);
    }

    private static Body build(List<Line> made) throws ReflectiveOperationException {
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        w.visit(Opcodes.V17, Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL, SELF + "Made", null, "java/lang/Object", new String[]{SELF + "$Body"});
        MethodVisitor m = w.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        m.visitCode();
        m.visitVarInsn(Opcodes.ALOAD, 0);
        m.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        m.visitInsn(Opcodes.RETURN);
        m.visitMaxs(0, 0);
        m.visitEnd();
        MethodVisitor run = w.visitMethod(Opcodes.ACC_PUBLIC, "run", "([F)V", null, null);
        run.visitCode();
        // in pieces, because Java leaves very long methods slow
        for (int i = 0, piece = 0; i < made.size(); piece++) {
            MethodVisitor p = w.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC, "piece" + piece, "([F)V", null, null);
            p.visitCode();
            for (int long_ = 0; i < made.size() && (long_ == 0 || long_ + made.get(i).node.size() < 700); i++) {
                long_ += made.get(i).node.size();
                p.visitVarInsn(Opcodes.ALOAD, 0);
                p.visitLdcInsn(made.get(i).place);
                made.get(i).node.write(p);
                p.visitMethodInsn(Opcodes.INVOKESTATIC, SELF, "sound", "(F)F", false);
                p.visitInsn(Opcodes.FASTORE);
            }
            p.visitInsn(Opcodes.RETURN);
            p.visitMaxs(0, 0);
            p.visitEnd();
            run.visitVarInsn(Opcodes.ALOAD, 1);
            run.visitMethodInsn(Opcodes.INVOKESTATIC, SELF + "Made", "piece" + piece, "([F)V", false);
        }
        run.visitInsn(Opcodes.RETURN);
        run.visitMaxs(0, 0);
        run.visitEnd();
        w.visitEnd();
        return (Body) MethodHandles.lookup().defineHiddenClass(w.toByteArray(), true).lookupClass().getConstructor().newInstance();
    }

    int size() { return places.size(); }

    int count() { return count; }

    int place(String name) { return places.computeIfAbsent(name, n -> places.size()); }

    void run(float[] v) { body.run(v); }

    private static JsonObject read(ZipFile file, String name) throws IOException {
        ZipEntry entry = file.getEntry(FOLDER + name);
        if (entry == null) throw new IOException("No " + name + " in " + file.getName());
        try (var in = new InputStreamReader(file.getInputStream(entry), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    private static void gather(ZipFile file, JsonObject part, List<Map.Entry<String, String>> all) throws IOException {
        if (part.has("model") && file.getEntry(FOLDER + part.get("model").getAsString()) != null) gather(file, read(file, part.get("model").getAsString()), all);
        if (part.has("animations")) for (JsonElement group : part.getAsJsonArray("animations"))
            for (var each : group.getAsJsonObject().entrySet()) all.add(Map.entry(each.getKey(), each.getValue().getAsString()));
        if (part.has("submodels")) for (JsonElement each : part.getAsJsonArray("submodels")) gather(file, each.getAsJsonObject(), all);
    }

    private static final Node[] NONE = {};

    private static Node number(float value) { return new Node("number", NONE, -1, value); }

    private static Node node(String op, Node... of) {
        Node made = new Node(op, of, -1, 0);
        for (Node each : of) if (!each.fixed()) return made;
        Class<?>[] kinds = new Class<?>[of.length];
        Object[] values = new Object[of.length];
        for (int i = 0; i < of.length; i++) {
            kinds[i] = float.class;
            values[i] = of[i].value;
        }
        try {
            return number((float) Formulas.class.getDeclaredMethod(op, kinds).invoke(null, values));
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("Doesn't know '" + op + "'", e);
        }
    }

    private static Node when(Node test, Node then, Node other) {
        return test.fixed() ? test.value != 0 ? then : other : new Node("if", new Node[]{test, then, other}, -1, 0);
    }

    private static boolean is(Node node, float value) { return node.fixed() && node.value == value; }

    // the small sums; the finished class calls them by these names

    static float sound(float a) { return Float.isFinite(a) ? a : 0; }
    static float add(float a, float b) { return a + b; }
    static float less(float a, float b) { return a - b; }
    static float times(float a, float b) { return a * b; }
    static float over(float a, float b) { return a / b; }
    static float rest(float a, float b) { return a % b; }
    static float minus(float a) { return -a; }
    static float not(float a) { return a == 0 ? 1 : 0; }
    static float yes(float a) { return a != 0 ? 1 : 0; }
    /** Close enough: the game's own sine and the pack's don't agree to the last digit. */
    static float same(float a, float b) { return Math.abs(a - b) < 1e-3F ? 1 : 0; }
    static float differ(float a, float b) { return Math.abs(a - b) < 1e-3F ? 0 : 1; }
    static float exactly(float a, float b) { return a == b ? 1 : 0; }
    static float below(float a, float b) { return a < b ? 1 : 0; }
    static float above(float a, float b) { return a > b ? 1 : 0; }
    static float atMost(float a, float b) { return a <= b ? 1 : 0; }
    static float atLeast(float a, float b) { return a >= b ? 1 : 0; }
    static float sin(float a) { return Mth.sin(a); }
    static float cos(float a) { return Mth.cos(a); }
    static float torad(float a) { return a * PI / 180; }
    static float todeg(float a) { return a * 180 / PI; }
    static float abs(float a) { return Math.abs(a); }
    static float sqrt(float a) { return (float) Math.sqrt(Math.max(0, a)); }
    static float exp(float a) { return (float) Math.exp(a); }
    static float pow(float a, float b) { return b == 2 ? a * a : (float) Math.pow(a, b); }
    static float round(float a) { return Math.round(a); }
    static float min(float a, float b) { return Math.min(a, b); }
    static float max(float a, float b) { return Math.max(a, b); }
    static float clamp(float a, float low, float high) { return Math.max(low, Math.min(high, a)); }
    static float between(float a, float low, float high) { return a >= low && a <= high ? 1 : 0; }
    static float wraprad(float a) { return a - 2 * PI * (float) Math.floor((a + PI) / (2 * PI)); }

    static float random(float seed) {
        int h = Float.floatToIntBits(seed) * 0x9E3779B9;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        return ((h ^ h >>> 13) & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Turns the text of one formula into steps. */
    private final class Reader {
        private final String s;
        private int i;

        Reader(String s) { this.s = s; }

        Node whole() {
            Node node = or();
            space();
            if (i < s.length()) throw new IllegalArgumentException("Can't read '" + s.substring(i) + "' in " + s);
            return node;
        }

        private void space() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

        private boolean take(String what) {
            space();
            if (!s.startsWith(what, i)) return false;
            i += what.length();
            return true;
        }

        private Node or() {
            Node a = and();
            while (take("||")) {
                Node l = a, r = and();
                a = is(l, 0) ? r : is(r, 0) ? l : l.fixed() || r.fixed() ? number(1) : when(l, number(1), node("yes", r));
            }
            return a;
        }

        private Node and() {
            Node a = compare();
            while (take("&&")) {
                Node l = a, r = compare();
                a = is(l, 0) || is(r, 0) ? number(0) : l.fixed() ? r : r.fixed() ? l : when(l, node("yes", r), number(0));
            }
            return a;
        }

        private Node compare() {
            Node a = sum();
            while (true) {
                Node l = a;
                if (take("==")) { Node r = sum(); a = node("same", l, r); }
                else if (take("!=")) { Node r = sum(); a = node("differ", l, r); }
                else if (take("<=")) { Node r = sum(); a = node("atMost", l, r); }
                else if (take(">=")) { Node r = sum(); a = node("atLeast", l, r); }
                else if (take("<")) { Node r = sum(); a = node("below", l, r); }
                else if (take(">")) { Node r = sum(); a = node("above", l, r); }
                else return a;
            }
        }

        private Node sum() {
            Node a = product();
            while (true) {
                Node l = a;
                if (take("+")) { Node r = product(); a = is(l, 0) ? r : is(r, 0) ? l : node("add", l, r); }
                else if (take("-")) { Node r = product(); a = is(r, 0) ? l : node("less", l, r); }
                else return a;
            }
        }

        private Node product() {
            Node a = single();
            while (true) {
                Node l = a;
                if (take("*")) { Node r = single(); a = is(l, 0) || is(r, 0) ? number(0) : is(l, 1) ? r : is(r, 1) ? l : node("times", l, r); }
                else if (take("/")) { Node r = single(); a = is(l, 0) ? number(0) : is(r, 1) ? l : node("over", l, r); }
                else if (take("%")) { Node r = single(); a = node("rest", l, r); }
                else return a;
            }
        }

        private Node single() {
            space();
            if (take("-")) { Node a = single(); return node("minus", a); }
            if (take("+")) return single();
            if (s.startsWith("!", i) && !s.startsWith("!=", i)) { i++; Node a = single(); return node("not", a); }
            if (take("(")) {
                Node a = or();
                if (!take(")")) throw new IllegalArgumentException("A bracket stays open in " + s);
                return a;
            }
            int from = i;
            if (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) {
                while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
                return number(Float.parseFloat(s.substring(from, i)));
            }
            while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_' || s.charAt(i) == '.')) i++;
            if (from == i) throw new IllegalArgumentException("Can't read '" + s.substring(i) + "' in " + s);
            String name = s.substring(from, i);
            if (take("(")) return call(name);
            if (name.equals("pi")) return number(PI);
            if (name.equals("true")) return number(1);
            if (name.equals("false")) return number(0);
            Float known = fixed.get(name);
            if (known != null) return number(known);
            if (!places.containsKey(name) && !written.contains(name)) return number(0);
            int at = place(name);
            return new Node("place", NONE, at, 0);
        }

        private Node call(String name) {
            if (name.equals("nbt")) { // what lies in a player's inventory, or a player's flying: never true for a citizen
                i = s.indexOf(')', i) + 1;
                return number(0);
            }
            List<Node> list = new ArrayList<>();
            do list.add(or()); while (take(","));
            if (!take(")")) throw new IllegalArgumentException("A bracket stays open in " + s);
            return switch (name) {
                case "if" -> chain(list, 0);
                case "min", "max" -> {
                    Node a = list.get(0);
                    for (Node each : list.subList(1, list.size())) a = node(name, a, each);
                    yield a;
                }
                case "in" -> {
                    Node a = number(0);
                    for (Node each : list.subList(1, list.size())) a = node("max", a, node("exactly", list.get(0), each));
                    yield a;
                }
                default -> node(name, list.toArray(Node[]::new));
            };
        }

        /** if(this, then that, or if this, then that, ..., otherwise) */
        private Node chain(List<Node> of, int at) {
            return at == of.size() - 1 ? of.get(at) : when(of.get(at), of.get(at + 1), chain(of, at + 2));
        }
    }
}
