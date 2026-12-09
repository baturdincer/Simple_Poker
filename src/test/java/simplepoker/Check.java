package simplepoker;

import java.util.Objects;

/** Minimal assertion helper so the tests run with a plain JDK (no JUnit download needed). */
public final class Check {
    private static int passed;
    private static int failed;
    private static String group = "";

    private Check() {
    }

    public static void group(String name) {
        group = name;
        System.out.println("== " + name);
    }

    public static void isTrue(boolean condition, String message) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("  FAIL [" + group + "] " + message);
        }
    }

    public static void equal(Object expected, Object actual, String message) {
        isTrue(Objects.equals(expected, actual), message + " (expected " + expected + ", got " + actual + ")");
    }

    public static int passed() {
        return passed;
    }

    public static int failed() {
        return failed;
    }
}
