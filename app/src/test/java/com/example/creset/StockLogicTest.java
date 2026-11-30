package com.example.creset;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.creset.data.ChangeWithProduct;
import com.example.creset.data.Product;
import com.example.creset.data.ProductStock;
import com.example.creset.data.StockChange;
import com.example.creset.model.HistoryBuilder;
import com.example.creset.model.HistoryEntry;
import com.example.creset.model.HistoryFilter;
import com.example.creset.model.StockCalculator;
import com.example.creset.model.StockRules;
import com.example.creset.util.CsvImporter;
import com.example.creset.util.Formatters;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class StockLogicTest {

    @Test
    public void status_matchesCresetReorderRules() {
        assertEquals(StockRules.Status.OK, StockRules.statusFor(1240, 500));
        assertEquals(StockRules.Status.NEAR, StockRules.statusFor(515, 500));
        assertEquals(StockRules.Status.NEAR, StockRules.statusFor(500, 500));
        assertEquals(StockRules.Status.LOW, StockRules.statusFor(499, 500));
        assertEquals(StockRules.Status.OUT, StockRules.statusFor(0, 500));
        assertEquals(StockRules.Status.OK, StockRules.statusFor(550, 500));
    }

    @Test
    public void alert_firesBelow250Only() {
        assertTrue(StockRules.needsAlert(249));
        assertFalse(StockRules.needsAlert(250));
        assertTrue(StockRules.needsReorder(410, 500));
        assertFalse(StockRules.needsReorder(500, 500));
    }

    @Test
    public void bar_putsReorderPointAtOneThird() {
        assertEquals(1f / 3f, StockRules.barFraction(500, 500), 0.001f);
        assertEquals(1f, StockRules.barFraction(5000, 500), 0.001f);
        assertEquals(0f, StockRules.barFraction(0, 500), 0.001f);
    }

    @Test
    public void history_runningBalanceIsPerProduct_newestFirst() {
        List<ChangeWithProduct> log = new ArrayList<>();
        log.add(change("c1", "berry", 800, 1000L, "Berry"));
        log.add(change("c2", "lemon", 1000, 2000L, "Lemon"));
        log.add(change("c3", "berry", -300, 3000L, "Berry"));
        log.add(change("c4", "berry", -48, 4000L, "Berry"));

        List<HistoryEntry> h = HistoryBuilder.build(log);

        assertEquals(4, h.size());
        assertEquals("c4", h.get(0).changeId);
        assertEquals("Anisha", h.get(0).userName);
        assertEquals(452, h.get(0).balanceAfter);
        assertEquals(500, h.get(1).balanceAfter);
        assertEquals(1000, h.get(2).balanceAfter);
        assertEquals(800, h.get(3).balanceAfter);
    }

    @Test
    public void historyFilter_byDirectionProductAndRange() {
        long now = System.currentTimeMillis();
        long tenDaysAgo = now - 10L * 24 * 60 * 60 * 1000;
        List<HistoryEntry> all = new ArrayList<>();
        all.add(entry("c1", "p1", -48, now));
        all.add(entry("c2", "p2", 600, now));
        all.add(entry("c3", "p1", 800, tenDaysAgo));

        assertEquals(3, HistoryFilter.apply(all, HistoryFilter.Direction.ALL, 0, null, now).size());
        assertEquals(2, HistoryFilter.apply(all, HistoryFilter.Direction.ALL, 7, null, now).size());
        assertEquals(1, HistoryFilter.apply(all, HistoryFilter.Direction.OUT, 0, null, now).size());
        assertEquals(1, HistoryFilter.apply(all, HistoryFilter.Direction.IN, 7, null, now).size());
        assertEquals(2, HistoryFilter.apply(all, HistoryFilter.Direction.ALL, 30, "p1", now).size());
    }

    @Test
    public void onHandIsSumOfChanges_sortedByName_andHistoryJoined() {
        List<Product> products = new ArrayList<>();
        products.add(new Product("berry", "Mixed Berry", 500, 3, 0));
        products.add(new Product("lemon", "Lemon Lime", 500, 1, 0));
        products.add(new Product("new", "Tropical", 500, 2, 0));
        List<StockChange> changes = new ArrayList<>();
        changes.add(new StockChange("c1", "berry", 800, "Production run received", null, 10, "u1", "Anisha"));
        changes.add(new StockChange("c2", "berry", -390, "Order shipped", null, 30, "u1", "Anisha"));
        changes.add(new StockChange("c3", "lemon", 860, "Opening count", null, 20, "u2", "Sam"));
        changes.add(new StockChange("c4", "deleted", 5, "x", null, 40, "u2", "Sam"));

        List<ProductStock> stock = StockCalculator.productStock(products, changes);
        assertEquals("Lemon Lime", stock.get(0).product.name);
        assertEquals(860, stock.get(0).onHand);
        assertEquals(410, stock.get(1).onHand);
        assertEquals(Long.valueOf(30), stock.get(1).lastChangeAt);
        assertEquals(0, stock.get(2).onHand);
        assertNull(stock.get(2).lastChangeAt);
        assertEquals(410, StockCalculator.onHand("berry", changes));

        List<ChangeWithProduct> joined = StockCalculator.joinOldestFirst(products, changes);
        assertEquals(3, joined.size());
        assertEquals("c1", joined.get(0).change.id);
        assertEquals("c3", joined.get(1).change.id);
        assertEquals("Lemon Lime", joined.get(1).productName);
    }

    @Test
    public void csv_withHeaderAndReorderColumn() {
        String csv = "Product,Units on hand,Reorder point\n"
                + "Mixed Berry,410,500\n"
                + "\"Lemon Lime\",\"1,240\",\n";
        CsvImporter.Result r = CsvImporter.parse(csv);
        assertEquals(2, r.rows.size());
        assertEquals("Mixed Berry", r.rows.get(0).name);
        assertEquals(410, r.rows.get(0).quantity);
        assertEquals(Integer.valueOf(500), r.rows.get(0).reorderPoint);
        assertEquals(1240, r.rows.get(1).quantity);
        assertNull(r.rows.get(1).reorderPoint);
        assertTrue(r.problems.isEmpty());
    }

    @Test
    public void csv_europeanSemicolonsAndColumnsInAnyOrder() {
        String csv = "﻿Stock;Flavor\n1.240;Unflavored\n515;Tropical\n";
        CsvImporter.Result r = CsvImporter.parse(csv);
        assertEquals(2, r.rows.size());
        assertEquals("Unflavored", r.rows.get(0).name);
        assertEquals(1240, r.rows.get(0).quantity);
    }

    @Test
    public void csv_noHeader_badRowsReported_duplicatesMerged() {
        String csv = "Tropical,515\nBerry,abc\n,20\nTropical,600\n\n";
        CsvImporter.Result r = CsvImporter.parse(csv);
        assertEquals(1, r.rows.size());
        assertEquals(600, r.rows.get(0).quantity);
        assertEquals(3, r.problems.size());
    }

    @Test
    public void parseCount_handlesExcelNumberFormats() {
        assertEquals(Integer.valueOf(1240), CsvImporter.parseCount("1,240"));
        assertEquals(Integer.valueOf(1240), CsvImporter.parseCount("1.240"));
        assertEquals(Integer.valueOf(1240), CsvImporter.parseCount("1240.0"));
        assertEquals(Integer.valueOf(12), CsvImporter.parseCount(" 12 "));
        assertNull(CsvImporter.parseCount("12.5"));
        assertNull(CsvImporter.parseCount("n/a"));
    }

    @Test
    public void formatters() {
        assertEquals("1,240", Formatters.count(1240));
        assertEquals("+600", Formatters.signed(600));
        assertEquals("−48", Formatters.signed(-48));

        Calendar c = Calendar.getInstance();
        c.set(2026, Calendar.OCTOBER, 27, 10, 47, 0);
        long now = c.getTimeInMillis();
        assertEquals("Today · Oct 27", Formatters.dayHeader(now, now));
        assertEquals("Updated today, 10:47 AM", Formatters.updatedLabel(now, now, false));
        c.add(Calendar.DAY_OF_YEAR, -1);
        assertEquals("Yesterday · Oct 26", Formatters.dayHeader(c.getTimeInMillis(), now));
        c.add(Calendar.DAY_OF_YEAR, -1);
        assertEquals("Sun · Oct 25", Formatters.dayHeader(c.getTimeInMillis(), now));
        assertEquals("No stock logged yet", Formatters.updatedLabel(null, now, false));
    }

    private static ChangeWithProduct change(String id, String productId, int delta, long time, String name) {
        ChangeWithProduct c = new ChangeWithProduct();
        c.change = new StockChange(id, productId, delta, "test", null, time, "u1", "Anisha");
        c.productName = name;
        c.reorderPoint = 500;
        return c;
    }

    private static HistoryEntry entry(String id, String productId, int delta, long time) {
        return new HistoryEntry(id, productId, "P" + productId, 0, 500, delta, "test", null, time, "Anisha", 0);
    }
}
