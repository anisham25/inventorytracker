package com.example.creset.model;

import androidx.annotation.Nullable;

public class HistoryEntry {
    public final String changeId;
    public final String productId;
    public final String productName;
    public final int colorIndex;
    public final int reorderPoint;
    public final int delta;
    public final String reason;
    @Nullable
    public final String note;
    public final long createdAt;
    public final String userName;
    public final int balanceAfter;

    public HistoryEntry(String changeId, String productId, String productName, int colorIndex,
                        int reorderPoint, int delta, String reason, @Nullable String note,
                        long createdAt, String userName, int balanceAfter) {
        this.changeId = changeId;
        this.productId = productId;
        this.productName = productName;
        this.colorIndex = colorIndex;
        this.reorderPoint = reorderPoint;
        this.delta = delta;
        this.reason = reason;
        this.note = note;
        this.createdAt = createdAt;
        this.userName = userName;
        this.balanceAfter = balanceAfter;
    }

    public boolean isStockIn() {
        return delta > 0;
    }
}
