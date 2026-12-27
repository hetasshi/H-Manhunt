package me.matistan05.minecraftmanhunt.update;

import java.math.BigInteger;
import java.util.Comparator;

final class VersionComparator implements Comparator<String> {
    static final VersionComparator INSTANCE = new VersionComparator();

    private VersionComparator() {
    }

    @Override
    public int compare(String first, String second) {
        String[] left = split(first);
        String[] right = split(second);
        for (int i = 0; i < Math.max(left.length, right.length); i++) {
            int result = compareParts(i < left.length ? left[i] : "0", i < right.length ? right[i] : "0");
            if (result != 0) {
                return result;
            }
        }
        return 0;
    }

    private static String[] split(String version) {
        return version.trim().replaceFirst("^[vV]", "").replaceFirst("\\+.*$", "").split("[.-]");
    }

    private static int compareParts(String left, String right) {
        boolean leftNumeric = left.matches("\\d+");
        boolean rightNumeric = right.matches("\\d+");
        if (leftNumeric && rightNumeric) {
            return new BigInteger(left).compareTo(new BigInteger(right));
        }
        return leftNumeric != rightNumeric ? Boolean.compare(leftNumeric, rightNumeric) : left.compareToIgnoreCase(right);
    }
}
