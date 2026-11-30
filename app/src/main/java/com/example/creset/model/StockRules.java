package com.example.creset.model;

public final class StockRules {

    public static final int DEFAULT_REORDER_POINT = 500;

    public static final int ALERT_LEVEL = 250;

    static final double NEAR_MARGIN = 0.10;

    public static final int BAR_SCALE = 3;

    private StockRules() {
    }

    public enum Status { OK, NEAR, LOW, OUT }

    public static Status statusFor(int onHand, int reorderPoint) {
        if (onHand <= 0) return Status.OUT;
        if (onHand < reorderPoint) return Status.LOW;
        int nearLimit = (int) Math.ceil(reorderPoint * (1 + NEAR_MARGIN));
        if (onHand < nearLimit) return Status.NEAR;
        return Status.OK;
    }

    public static boolean needsReorder(int onHand, int reorderPoint) {
        Status s = statusFor(onHand, reorderPoint);
        return s == Status.LOW || s == Status.OUT;
    }

    public static boolean needsAlert(int onHand) {
        return onHand < ALERT_LEVEL;
    }

    public static float barFraction(int onHand, int reorderPoint) {
        int max = Math.max(1, reorderPoint * BAR_SCALE);
        float f = onHand / (float) max;
        return Math.max(0f, Math.min(1f, f));
    }
}
