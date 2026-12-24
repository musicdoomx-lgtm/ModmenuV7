package com.example.modmenu;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parser dan penjalan script. Java murni, tidak bergantung pada Android. */
public final class Script {

    public static final class Cmd {
        public final String op;
        public final int[] a;
        int jump; // repeat: indeks end, end: indeks repeat

        Cmd(String op, int[] a) {
            this.op = op;
            this.a = a;
        }
    }

    private final List<Cmd> cmds;
    private final Deque<int[]> loops = new ArrayDeque<>(); // {indeks repeat, sisa}
    private int pc = 0;

    private Script(List<Cmd> cmds) {
        this.cmds = cmds;
    }

    private static final Pattern HOTKEY = Pattern.compile("^[~*$!^+#<>]*\\w+::(.*)$");
    private static final Pattern STATEMENT = Pattern.compile("^([a-z]+)(?![a-z0-9_])(.*)$");

    /** Membaca sebagian sintaks AutoHotkey (v1 dan v2). */
    public static Script parse(String source) {
        List<Cmd> out = new ArrayList<>();
        Deque<Integer> blocks = new ArrayDeque<>(); // indeks repeat, atau -1 untuk blok biasa
        int pendingLoop = -1;                       // Loop yang masih menunggu "{"
        int hotkeys = 0;
        boolean comment = false;
        String[] lines = source.split("\n");

        for (int n = 0; n < lines.length; n++) {
            String line = lines[n].trim().toLowerCase(Locale.ROOT);
            if (comment) {
                if (line.startsWith("*/") || line.endsWith("*/")) comment = false;
                continue;
            }
            if (line.startsWith("/*")) {
                comment = !line.endsWith("*/");
                continue;
            }
            line = line.replaceFirst("(^|\\s);.*$", "").trim();
            if (line.isEmpty() || line.startsWith("#")) continue;

            Matcher hotkey = HOTKEY.matcher(line);
            if (hotkey.matches()) {
                line = hotkey.group(1).trim();
                if (line.matches("(exitapp|reload|pause|suspend)\\b.*")) continue;
                if (++hotkeys > 1) throw error(n, "hanya boleh satu hotkey berisi aksi");
                if (line.isEmpty()) continue;
            }

            if (line.startsWith("{")) {
                blocks.push(pendingLoop >= 0 ? pendingLoop : -1);
                pendingLoop = -1;
                line = line.substring(1).trim();
                if (line.isEmpty()) continue;
            }
            if (pendingLoop >= 0) throw error(n, "Loop harus diikuti { }");

            if (line.equals("}")) {
                if (blocks.isEmpty()) throw error(n, "} tanpa {");
                int start = blocks.pop();
                if (start >= 0) {
                    if (start == out.size() - 1) throw error(n, "isi Loop kosong");
                    Cmd end = new Cmd("end", new int[0]);
                    end.jump = start;
                    out.get(start).jump = out.size();
                    out.add(end);
                }
                continue;
            }

            Matcher m = STATEMENT.matcher(line);
            if (!m.matches()) throw error(n, "tidak dikenali: " + line);
            String name = m.group(1);
            String rest = m.group(2).trim();

            boolean brace = name.equals("loop") && rest.endsWith("{");
            if (brace) rest = rest.substring(0, rest.length() - 1).trim();
            if (rest.startsWith("(") && rest.endsWith(")")) rest = rest.substring(1, rest.length() - 1);
            rest = rest.replace("\"", "").replaceFirst("^\\s*,", "").trim();
            String[] args = rest.isEmpty() ? new String[0] : rest.split("\\s*,\\s*|\\s+");

            switch (name) {
                case "click": {
                    List<Integer> nums = new ArrayList<>();
                    for (String s : args) {
                        if (!s.equals("left")) nums.add(number(n, s));
                    }
                    if (nums.size() < 2 || nums.size() > 3) throw error(n, "tulis: Click x, y");
                    addClicks(out, n, nums.get(0), nums.get(1), nums.size() == 3 ? nums.get(2) : 1);
                    break;
                }
                case "mouseclick": {
                    if (args.length < 3 || args.length > 4 || !args[0].equals("left")) {
                        throw error(n, "tulis: MouseClick, left, x, y");
                    }
                    addClicks(out, n, number(n, args[1]), number(n, args[2]),
                            args.length == 4 ? number(n, args[3]) : 1);
                    break;
                }
                case "mouseclickdrag": {
                    if (args.length < 5 || args.length > 6 || !args[0].equals("left")) {
                        throw error(n, "tulis: MouseClickDrag, left, x1, y1, x2, y2");
                    }
                    int speed = args.length == 6 ? Math.min(number(n, args[5]), 100) : 2;
                    out.add(new Cmd("swipe", new int[]{number(n, args[1]), number(n, args[2]),
                            number(n, args[3]), number(n, args[4]), 300 + speed * 10}));
                    break;
                }
                case "sleep":
                    if (args.length != 1) throw error(n, "tulis: Sleep 500");
                    out.add(new Cmd("wait", new int[]{number(n, args[0])}));
                    break;
                case "loop": {
                    if (args.length > 1) throw error(n, "tulis: Loop 5 { ... }");
                    int count = args.length == 0 ? 0 : number(n, args[0]); // 0 = tanpa henti
                    if (args.length == 1 && count == 0) throw error(n, "jumlah Loop minimal 1");
                    out.add(new Cmd("repeat", new int[]{count}));
                    if (brace) blocks.push(out.size() - 1);
                    else pendingLoop = out.size() - 1;
                    break;
                }
                case "return":
                case "exitapp":
                case "coordmode":
                case "sendmode":
                case "setbatchlines":
                case "setworkingdir":
                case "setmousedelay":
                case "setdefaultmousespeed":
                    break;
                default:
                    throw error(n, "perintah belum didukung: " + name);
            }
        }
        if (pendingLoop >= 0 || !blocks.isEmpty()) {
            throw new IllegalArgumentException("Kurung kurawal { } belum lengkap");
        }
        if (out.isEmpty()) throw new IllegalArgumentException("Script kosong");
        return new Script(out);
    }

    private static void addClicks(List<Cmd> out, int line, int x, int y, int count) {
        if (count < 1 || count > 100) throw error(line, "jumlah klik harus 1-100");
        for (int i = 0; i < count; i++) out.add(new Cmd("tap", new int[]{x, y}));
    }

    private static int number(int line, String s) {
        if (!s.matches("\\d{1,9}")) throw error(line, "harus angka bulat: " + s);
        return Integer.parseInt(s);
    }

    private static IllegalArgumentException error(int line, String msg) {
        return new IllegalArgumentException("Baris " + (line + 1) + ": " + msg);
    }

    /** Aksi berikutnya (tap/hold/swipe/wait), atau null kalau sudah selesai. */
    public Cmd next() {
        while (pc < cmds.size()) {
            Cmd c = cmds.get(pc);
            if (c.op.equals("repeat")) {
                loops.push(new int[]{pc, c.a[0]}); // 0 = tanpa henti
                pc++;
            } else if (c.op.equals("end")) {
                int[] loop = loops.peek();
                if (loop[1] == 0 || --loop[1] > 0) {
                    pc = loop[0] + 1;
                } else {
                    loops.pop();
                    pc++;
                }
            } else {
                pc++;
                return c;
            }
        }
        return null;
    }
}
