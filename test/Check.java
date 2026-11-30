class Check {
    static int ok = 0, bad = 0;
    static void check(String name, boolean c) {
        System.out.println((c ? "PASS " : "FAIL ") + name);
        if (c) ok++; else bad++;
    }
    interface Thrower { void run() throws Exception; }
    static void throwsMsg(String name, Class<? extends Exception> type, String part, Thrower t) {
        try { t.run(); check(name + " (không ném lỗi)", false); }
        catch (Exception e) {
            check(name + " -> " + e.getMessage(), type.isInstance(e) && e.getMessage().contains(part));
        }
    }
    static void finish() {
        System.out.println("\nTổng: " + ok + " đạt, " + bad + " lỗi");
        if (bad > 0) System.exit(1);
    }
}
