package com.example.creset.model;

import com.example.creset.data.ChangeWithProduct;
import com.example.creset.data.Product;
import com.example.creset.data.ProductStock;
import com.example.creset.data.StockChange;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StockCalculator {

    private StockCalculator() {
    }

    public static List<ProductStock> productStock(List<Product> products, List<StockChange> changes) {
        Map<String, Integer> totals = new HashMap<>();
        Map<String, Long> latest = new HashMap<>();
        for (StockChange c : changes) {
            Integer t = totals.get(c.productId);
            totals.put(c.productId, (t == null ? 0 : t) + c.delta);
            Long l = latest.get(c.productId);
            if (l == null || c.createdAt > l) latest.put(c.productId, c.createdAt);
        }
        List<ProductStock> out = new ArrayList<>();
        for (Product p : products) {
            Integer t = totals.get(p.id);
            out.add(new ProductStock(p, t == null ? 0 : t, latest.get(p.id)));
        }
        Collections.sort(out, (a, b) -> a.product.name.compareToIgnoreCase(b.product.name));
        return out;
    }

    public static int onHand(String productId, List<StockChange> changes) {
        int total = 0;
        for (StockChange c : changes) if (c.productId.equals(productId)) total += c.delta;
        return total;
    }

    public static List<ChangeWithProduct> joinOldestFirst(List<Product> products, List<StockChange> changes) {
        Map<String, Product> byId = new HashMap<>();
        for (Product p : products) byId.put(p.id, p);

        List<StockChange> sorted = new ArrayList<>(changes);
        Collections.sort(sorted, (a, b) -> {
            int byTime = Long.compare(a.createdAt, b.createdAt);
            return byTime != 0 ? byTime : a.id.compareTo(b.id);
        });

        List<ChangeWithProduct> out = new ArrayList<>();
        for (StockChange c : sorted) {
            Product p = byId.get(c.productId);
            if (p == null) continue;
            ChangeWithProduct row = new ChangeWithProduct();
            row.change = c;
            row.productName = p.name;
            row.colorIndex = p.colorIndex;
            row.reorderPoint = p.reorderPoint;
            out.add(row);
        }
        return out;
    }
}
