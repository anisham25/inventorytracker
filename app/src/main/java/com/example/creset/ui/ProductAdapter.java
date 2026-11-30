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
import com.example.creset.data.ProductStock;
import com.example.creset.model.StockRules;
import com.example.creset.util.Formatters;
import com.example.creset.util.ProductColors;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.Holder> {

    public interface Listener {
        void onProductClick(ProductStock item);

        void onProductLongClick(ProductStock item);
    }

    private final Listener listener;
    private final List<ProductStock> items = new ArrayList<>();

    public ProductAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<ProductStock> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_product, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        ProductStock item = items.get(position);
        Context ctx = h.itemView.getContext();
        int onHand = item.onHand;
        int reorder = item.product.reorderPoint;
        StockRules.Status status = StockRules.statusFor(onHand, reorder);

        h.name.setText(item.product.name);
        h.updated.setText(Formatters.updatedLabel(item.lastChangeAt, System.currentTimeMillis(),
                DateFormat.is24HourFormat(ctx)));
        h.count.setText(Formatters.count(onHand));

        h.tile.setBackgroundTintList(ColorStateList.valueOf(ProductColors.tile(item.product.colorIndex)));
        h.bottle.setImageTintList(ColorStateList.valueOf(ProductColors.bottle(item.product.colorIndex)));

        int fg, bg, label;
        switch (status) {
            case OUT:
                fg = R.color.status_low; bg = R.color.status_low_bg; label = R.string.status_out;
                break;
            case LOW:
                fg = R.color.status_low; bg = R.color.status_low_bg; label = R.string.status_low;
                break;
            case NEAR:
                fg = R.color.status_near; bg = R.color.status_near_bg; label = R.string.status_near;
                break;
            default:
                fg = R.color.status_ok; bg = R.color.status_ok_bg; label = R.string.status_ok;
        }
        boolean low = status == StockRules.Status.LOW || status == StockRules.Status.OUT;
        h.badge.setText(label);
        h.badge.setTextColor(ContextCompat.getColor(ctx, fg));
        h.badge.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, bg)));
        h.count.setTextColor(ContextCompat.getColor(ctx, low ? R.color.status_low : R.color.creset_text));
        h.card.setStrokeColor(ContextCompat.getColor(ctx, low ? R.color.status_low_border : R.color.creset_outline));

        int barColor = status == StockRules.Status.OK ? R.color.creset_primary : fg;
        h.bar.setStock(onHand, reorder, ContextCompat.getColor(ctx, barColor));

        h.card.setOnClickListener(v -> listener.onProductClick(item));
        h.card.setOnLongClickListener(v -> {
            listener.onProductLongClick(item);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final View tile;
        final ImageView bottle;
        final TextView name, updated, count, badge;
        final StockBarView bar;

        Holder(View v) {
            super(v);
            card = v.findViewById(R.id.card);
            tile = v.findViewById(R.id.tile);
            bottle = v.findViewById(R.id.bottle);
            name = v.findViewById(R.id.name);
            updated = v.findViewById(R.id.updated);
            count = v.findViewById(R.id.count);
            badge = v.findViewById(R.id.badge);
            bar = v.findViewById(R.id.bar);
        }
    }
}
