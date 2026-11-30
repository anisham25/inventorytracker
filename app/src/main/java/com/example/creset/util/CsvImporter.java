package com.example.creset.util;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class CsvImporter {

    public static final class Row {
        public final String name;
        public final int quantity;
        @Nullable
        public final Integer reorderPoint;

        public Row(String name, int quantity, @Nullable Integer reorderPoint) {
            this.name = name;
            this.quantity = quantity;
            this.reorderPoint = reorderPoint;
        }
    }

    public static final class Result {
        public final List<Row> rows;
        public final List<String> problems;

        Result(List<Row> rows, List<String> problems) {
            this.rows = rows;
            this.problems = problems;
        }
    }

    private static final Pattern NAME_HEADER =
            Pattern.compile(".*(product|name|flavou?r|item|sku|description).*");
    private static final Pattern QTY_HEADER =
            Pattern.compile(".*(qty|quantity|units|on hand|onhand|stock|count|inventory|amount).*");
    private static final Pattern REORDER_HEADER =
            Pattern.compile(".*(reorder|threshold|minimum|min\\b|par).*");
    private static final Pattern GROUPED_INT = Pattern.compile("-?\\d{1,3}([.,]\\d{3})+");

    private CsvImporter() {
    }

    public static Result parse(String text) {
        List<String> problems = new ArrayList<>();
        Map<String, Row> byName = new LinkedHashMap<>();
        if (text == null) return new Result(new ArrayList<>(), problems);

        if (!text.isEmpty() && text.charAt(0) == '﻿') text = text.substring(1);
        String[] lines = text.split("\\r\\n|\\n|\\r");
        char delimiter = detectDelimiter(lines);

        int nameCol = 0, qtyCol = 1, reorderCol = 2;
        boolean headerChecked = false;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.trim().isEmpty()) continue;
            List<String> cells = splitLine(line, delimiter);
            if (allBlank(cells)) continue;

            if (!headerChecked) {
                headerChecked = true;
                int[] cols = headerColumns(cells);
                if (cols != null) {
                    nameCol = cols[0];
                    qtyCol = cols[1];
                    reorderCol = cols[2];
                    continue;
                }
            }

            int lineNo = i + 1;
            String name = cell(cells, nameCol).trim();
            String qtyText = cell(cells, qtyCol);
            if (name.isEmpty()) {
                problems.add("Line " + lineNo + ": skipped (no product name)");
                continue;
            }
            Integer qty = parseCount(qtyText);
            if (qty == null) {
                problems.add("Line " + lineNo + ": skipped \"" + name + "\" (quantity \""
                        + qtyText.trim() + "\" is not a number)");
                continue;
            }
            if (qty < 0) {
                problems.add("Line " + lineNo + ": skipped \"" + name + "\" (negative quantity)");
                continue;
            }
            Integer reorder = null;
            if (reorderCol >= 0) {
                String reorderText = cell(cells, reorderCol);
                if (!reorderText.trim().isEmpty()) {
                    reorder = parseCount(reorderText);
                    if (reorder == null || reorder < 0) {
                        problems.add("Line " + lineNo + ": ignored reorder point for \"" + name + "\"");
                        reorder = null;
                    }
                }
            }
            String key = name.toLowerCase(Locale.ROOT);
            if (byName.containsKey(key)) {
                problems.add("Line " + lineNo + ": \"" + name + "\" appears more than once — used the last row");
            }
            byName.put(key, new Row(name, qty, reorder));
        }
        return new Result(new ArrayList<>(byName.values()), problems);
    }

    @Nullable
    public static Integer parseCount(String raw) {
        if (raw == null) return null;
        String s = raw.trim().replace(" ", "").replace(" ", "");
        if (s.isEmpty()) return null;
        try {
            if (GROUPED_INT.matcher(s).matches()) {
                return Integer.parseInt(s.replace(",", "").replace(".", ""));
            }
            double d = Double.parseDouble(s.replace(',', '.'));
            if (Math.abs(d - Math.rint(d)) > 1e-9) return null;
            if (Math.abs(d) > Integer.MAX_VALUE) return null;
            return (int) Math.rint(d);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static char detectDelimiter(String[] lines) {
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            int commas = 0, semis = 0, tabs = 0;
            boolean quoted = false;
            for (char c : line.toCharArray()) {
                if (c == '"') quoted = !quoted;
                else if (!quoted && c == ',') commas++;
                else if (!quoted && c == ';') semis++;
                else if (!quoted && c == '\t') tabs++;
            }
            if (tabs > commas && tabs > semis) return '\t';
            return semis > commas ? ';' : ',';
        }
        return ',';
    }

    static List<String> splitLine(String line, char delimiter) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == delimiter) {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }

    @Nullable
    static int[] headerColumns(List<String> cells) {
        int name = -1, qty = -1, reorder = -1;
        boolean anyNumber = false;
        for (int c = 0; c < cells.size(); c++) {
            String h = cells.get(c).trim().toLowerCase(Locale.ROOT);
            if (parseCount(h) != null) anyNumber = true;
            if (reorder < 0 && REORDER_HEADER.matcher(h).matches()) reorder = c;
            else if (qty < 0 && QTY_HEADER.matcher(h).matches()) qty = c;
            else if (name < 0 && NAME_HEADER.matcher(h).matches()) name = c;
        }
        if (anyNumber) return null;
        if (name < 0) name = 0;
        if (qty < 0) qty = (name == 0) ? 1 : 0;
        return new int[]{name, qty, reorder};
    }

    private static String cell(List<String> cells, int index) {
        return index >= 0 && index < cells.size() ? cells.get(index) : "";
    }

    private static boolean allBlank(List<String> cells) {
        for (String c : cells) if (!c.trim().isEmpty()) return false;
        return true;
    }
}
