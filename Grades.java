package com.collegedesk.common;

public final class Grades {
    private Grades() {}

    public static String of(double marks, double max) {
        if (max <= 0) return "F";
        double p = marks * 100.0 / max;
        if (p >= 90) return "O";
        if (p >= 80) return "A+";
        if (p >= 70) return "A";
        if (p >= 60) return "B+";
        if (p >= 50) return "B";
        if (p >= 40) return "C";
        return "F";
    }
}
