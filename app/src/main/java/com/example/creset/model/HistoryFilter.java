package com.example.creset.model;

import androidx.annotation.Nullable;

import com.example.creset.util.Formatters;

import java.util.ArrayList;
import java.util.List;

public final class HistoryFilter {

    public enum Direction { ALL, IN, OUT }

    private HistoryFilter() {
    }

    public static List<HistoryEntry> apply(@Nullable List<HistoryEntry> all, Direction direction,
                                           int rangeDays, @Nullable String productId, long now) {
        List<HistoryEntry> out = new ArrayList<>();
        if (all == null) return out;
        for (HistoryEntry e : all) {
            if (direction == Direction.IN && e.delta < 0) continue;
            if (direction == Direction.OUT && e.delta > 0) continue;
            if (productId != null && !productId.equals(e.productId)) continue;
            if (rangeDays > 0 && Formatters.daysBetween(e.createdAt, now) >= rangeDays) continue;
            out.add(e);
        }
        return out;
    }
}
