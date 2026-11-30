package com.example.creset.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.creset.R;
import com.example.creset.model.HistoryEntry;
import com.example.creset.util.Formatters;

import java.util.ArrayList;
import java.util.List;

public class HistoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface Listener {
        void onEntryLongClick(HistoryEntry entry);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ROW = 1;

    private final List<Object> items = new ArrayList<>();
    private final Listener listener;

    private static final class Row {
        final HistoryEntry entry;
        final boolean first, last;

        Row(HistoryEntry entry, boolean first, boolean last) {
            this.entry = entry;
            this.first = first;
            this.last = last;
        }
    }

    public HistoryAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<HistoryEntry> entries) {
        items.clear();
        long now = System.currentTimeMillis();
        if (entries != null) {
            for (int i = 0; i < entries.size(); i++) {
                HistoryEntry e = entries.get(i);
                boolean first = i == 0 || !sameDay(entries.get(i - 1).createdAt, e.createdAt);
                boolean last = i == entries.size() - 1 || !sameDay(entries.get(i + 1).createdAt, e.createdAt);
                if (first) items.add(Formatters.dayHeader(e.createdAt, now));
                items.add(new Row(e, first, last));
            }
        }
        notifyDataSetChanged();
    }

    private static boolean sameDay(long a, long b) {
        return Formatters.startOfDay(a) == Formatters.startOfDay(b);
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position) instanceof String ? TYPE_HEADER : TYPE_ROW;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(inf.inflate(R.layout.item_history_header, parent, false));
        }
        return new RowHolder(inf.inflate(R.layout.item_history_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object item = items.get(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).header.setText((String) item);
            return;
        }
        Row row = (Row) item;
        HistoryEntry e = row.entry;
        RowHolder h = (RowHolder) holder;
        Context ctx = h.itemView.getContext();

        int bg;
        if (row.first && row.last) bg = R.drawable.bg_row_single;
        else if (row.first) bg = R.drawable.bg_row_top;
        else if (row.last) bg = R.drawable.bg_row_bottom;
        else bg = R.drawable.bg_row_middle;
        h.itemView.setBackgroundResource(bg);

        boolean in = e.isStockIn();
        int before = e.balanceAfter - e.delta;
        boolean afterLow = e.balanceAfter < e.reorderPoint;
        boolean crossedLow = !in && afterLow && before >= e.reorderPoint;

        int circle, arrow;
        if (in) {
            circle = R.color.status_ok_bg;
            arrow = R.color.status_ok;
        } else if (crossedLow) {
            circle = R.color.status_low_bg;
            arrow = R.color.status_low;
        } else {
            circle = R.color.creset_neutral_chip;
            arrow = R.color.creset_text;
        }
        h.circle.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, circle)));
        h.icon.setImageResource(in ? R.drawable.ic_arrow_up : R.drawable.ic_arrow_down);
        h.icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, arrow)));

        h.name.setText(e.productName);
        String who = e.userName == null || e.userName.isEmpty() ? "" : " · " + e.userName;
        h.subtitle.setText(e.reason + " · " + Formatters.time(e.createdAt, DateFormat.is24HourFormat(ctx)) + who);
        if (e.note != null && !e.note.isEmpty()) {
            h.note.setText(e.note);
            h.note.setVisibility(View.VISIBLE);
        } else {
            h.note.setVisibility(View.GONE);
        }

        h.delta.setText(Formatters.signed(e.delta));
        h.delta.setTextColor(ContextCompat.getColor(ctx, in ? R.color.status_ok : R.color.creset_text));

        String after = "→ " + Formatters.count(e.balanceAfter);
        if (afterLow) {
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(after);
            sb.append(" · ");
            int start = sb.length();
            sb.append("low");
            sb.setSpan(new android.text.style.ForegroundColorSpan(ContextCompat.getColor(ctx, R.color.status_low)),
                    start, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                    start, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            h.after.setText(sb);
        } else {
            h.after.setText(after);
        }

        h.itemView.setOnLongClickListener(v -> {
            listener.onEntryLongClick(e);
            return true;
        });
    }

    static class HeaderHolder extends RecyclerView.ViewHolder {
        final TextView header;

        HeaderHolder(View v) {
            super(v);
            header = v.findViewById(R.id.header);
        }
    }

    static class RowHolder extends RecyclerView.ViewHolder {
        final View circle;
        final ImageView icon;
        final TextView name, subtitle, note, delta, after;

        RowHolder(View v) {
            super(v);
            circle = v.findViewById(R.id.dir_circle);
            icon = v.findViewById(R.id.dir_icon);
            name = v.findViewById(R.id.name);
            subtitle = v.findViewById(R.id.subtitle);
            note = v.findViewById(R.id.note);
            delta = v.findViewById(R.id.delta);
            after = v.findViewById(R.id.after);
        }
    }
}
