package com.example.creset.model;

import com.example.creset.data.ChangeWithProduct;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class HistoryBuilder {

    private HistoryBuilder() {
    }

    public static List<HistoryEntry> build(List<ChangeWithProduct> oldestFirst) {
        List<HistoryEntry> out = new ArrayList<>();
        if (oldestFirst == null) return out;

        Map<String, Integer> running = new HashMap<>();
        for (ChangeWithProduct row : oldestFirst) {
            String productId = row.change.productId;
            Integer before = running.get(productId);
            int balance = (before == null ? 0 : before) + row.change.delta;
            running.put(productId, balance);
            out.add(new HistoryEntry(
                    row.change.id,
                    productId,
                    row.productName,
                    row.colorIndex,
                    row.reorderPoint,
                    row.change.delta,
                    row.change.reason,
                    row.change.note,
                    row.change.createdAt,
                    row.change.userName,
                    balance));
        }
        Collections.reverse(out);
        return out;
    }
}
