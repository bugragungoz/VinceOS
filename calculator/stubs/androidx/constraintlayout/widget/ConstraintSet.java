package androidx.constraintlayout.widget;

public class ConstraintSet {
    public Constraint getConstraint(int id) { throw new RuntimeException(); }

    public static class Constraint { public final Layout layout = null; }
    public static class Layout { public float heightPercent; }
}
