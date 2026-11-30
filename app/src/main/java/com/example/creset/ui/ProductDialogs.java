package com.example.creset.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.example.creset.R;
import com.example.creset.data.InventoryRepository;
import com.example.creset.data.ProductStock;
import com.example.creset.model.StockRules;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public final class ProductDialogs {

    private ProductDialogs() {
    }

    public static void showAdd(Context ctx, InventoryViewModel vm) {
        show(ctx, vm, null);
    }

    public static void showEdit(Context ctx, InventoryViewModel vm, ProductStock item) {
        show(ctx, vm, item);
    }

    private static void show(Context ctx, InventoryViewModel vm, @Nullable ProductStock existing) {
        View form = LayoutInflater.from(ctx).inflate(R.layout.dialog_product, null);
        TextInputLayout nameLayout = form.findViewById(R.id.name_layout);
        TextInputLayout reorderLayout = form.findViewById(R.id.reorder_layout);
        TextInputLayout startLayout = form.findViewById(R.id.start_layout);
        TextInputEditText nameInput = form.findViewById(R.id.name_input);
        TextInputEditText reorderInput = form.findViewById(R.id.reorder_input);
        TextInputEditText startInput = form.findViewById(R.id.start_input);

        boolean editing = existing != null;
        if (editing) {
            nameInput.setText(existing.product.name);
            reorderInput.setText(String.valueOf(existing.product.reorderPoint));
            startLayout.setVisibility(View.GONE);
        } else {
            reorderInput.setText(String.valueOf(StockRules.DEFAULT_REORDER_POINT));
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(ctx)
                .setTitle(editing ? R.string.edit_product : R.string.add_product)
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null);
        if (editing) builder.setNeutralButton(R.string.delete, null);

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = text(nameInput);
                Integer reorder = parse(text(reorderInput));
                Integer start = text(startInput).isEmpty() ? Integer.valueOf(0) : parse(text(startInput));

                nameLayout.setError(name.isEmpty() ? "Enter a product name" : null);
                reorderLayout.setError(reorder == null ? "Enter a whole number" : null);
                startLayout.setError(start == null ? "Enter a whole number" : null);
                if (name.isEmpty() || reorder == null || start == null) return;

                if (editing) {
                    vm.updateProduct(existing.product.id, name, reorder, new InventoryRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            dialog.dismiss();
                        }

                        @Override
                        public void onError(String message) {
                            nameLayout.setError(message);
                        }
                    });
                } else {
                    vm.addProduct(name, reorder, start, new InventoryRepository.Callback<String>() {
                        @Override
                        public void onSuccess(String id) {
                            dialog.dismiss();
                        }

                        @Override
                        public void onError(String message) {
                            nameLayout.setError(message);
                        }
                    });
                }
            });
            if (editing) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                    dialog.dismiss();
                    confirmDelete(ctx, vm, existing);
                });
            }
        });
        dialog.show();
    }

    private static void confirmDelete(Context ctx, InventoryViewModel vm, ProductStock item) {
        new MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.delete_product_title)
                .setMessage(item.product.name + ": " + ctx.getString(R.string.delete_product_body))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) ->
                        vm.deleteProduct(item.product.id, new InventoryRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void result) {
                                Toast.makeText(ctx, item.product.name + " deleted", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(ctx, message, Toast.LENGTH_LONG).show();
                            }
                        }))
                .show();
    }

    private static String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    @Nullable
    private static Integer parse(String s) {
        try {
            int v = Integer.parseInt(s);
            return v >= 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
