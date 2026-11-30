package com.example.creset;

import android.os.Bundle;
import android.view.Menu;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.creset.data.InventoryRepository;
import com.example.creset.data.ProductStock;
import com.example.creset.model.HistoryEntry;
import com.example.creset.model.HistoryFilter;
import com.example.creset.ui.HistoryAdapter;
import com.example.creset.ui.InventoryViewModel;
import com.example.creset.ui.ScreenSetup;
import com.example.creset.util.Formatters;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

public class HistoryActivity extends AppCompatActivity implements HistoryAdapter.Listener {

    private InventoryViewModel vm;
    private BottomNavigationView bottomNav;
    private HistoryAdapter adapter;
    private Chip chipRange, chipProduct;
    private TextView empty;
    private final List<String> menuProductIds = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ScreenSetup.edgeToEdge(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);
        ScreenSetup.padForStatusBar(findViewById(R.id.root));

        vm = new ViewModelProvider(this).get(InventoryViewModel.class);
        bottomNav = ScreenSetup.setupBottomNav(this, R.id.nav_history);

        RecyclerView list = findViewById(R.id.history_list);
        empty = findViewById(R.id.history_empty);
        adapter = new HistoryAdapter(this);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        ChipGroup group = findViewById(R.id.filter_chips);
        int checked = vm.getDirection() == HistoryFilter.Direction.IN ? R.id.chip_in
                : vm.getDirection() == HistoryFilter.Direction.OUT ? R.id.chip_out : R.id.chip_all;
        group.check(checked);
        group.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            vm.setDirection(id == R.id.chip_in ? HistoryFilter.Direction.IN
                    : id == R.id.chip_out ? HistoryFilter.Direction.OUT
                    : HistoryFilter.Direction.ALL);
        });

        chipRange = findViewById(R.id.chip_range);
        chipRange.setOnClickListener(this::showRangeMenu);
        chipRange.setOnCloseIconClickListener(this::showRangeMenu);

        chipProduct = findViewById(R.id.chip_product);
        chipProduct.setOnClickListener(this::showProductMenu);
        chipProduct.setOnCloseIconClickListener(this::showProductMenu);

        vm.getFilteredHistory().observe(this, this::render);
        vm.getProducts().observe(this, p -> updateChipLabels());
        updateChipLabels();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ScreenSetup.markSelected(bottomNav, R.id.nav_history);
    }

    private void render(@Nullable List<HistoryEntry> entries) {
        adapter.submit(entries);
        empty.setVisibility(entries == null || entries.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showRangeMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        Menu m = menu.getMenu();
        m.add(0, 7, 0, R.string.range_7);
        m.add(0, 30, 1, R.string.range_30);
        m.add(0, 0, 2, R.string.range_all);
        menu.setOnMenuItemClickListener(item -> {
            vm.setRangeDays(item.getItemId());
            updateChipLabels();
            return true;
        });
        menu.show();
    }

    private void showProductMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        Menu m = menu.getMenu();
        m.add(0, 0, 0, R.string.all_products);
        menuProductIds.clear();
        List<ProductStock> products = vm.getProducts().getValue();
        if (products != null) {
            for (ProductStock p : products) {
                menuProductIds.add(p.product.id);
                m.add(0, menuProductIds.size(), menuProductIds.size(), p.product.name);
            }
        }
        menu.setOnMenuItemClickListener(item -> {
            int pos = item.getItemId();
            vm.setProductFilter(pos == 0 ? null : menuProductIds.get(pos - 1));
            updateChipLabels();
            return true;
        });
        menu.show();
    }

    private void updateChipLabels() {
        int days = vm.getRangeDays();
        chipRange.setText(days == 7 ? R.string.range_7 : days == 30 ? R.string.range_30 : R.string.range_all);

        String productId = vm.getProductFilter();
        String label = getString(R.string.all_products);
        if (productId != null) {
            List<ProductStock> products = vm.getProducts().getValue();
            boolean found = false;
            if (products != null) {
                for (ProductStock p : products) {
                    if (p.product.id.equals(productId)) {
                        label = p.product.name;
                        found = true;
                    }
                }
            }
            if (!found && products != null) vm.setProductFilter(null);
        }
        chipProduct.setText(label);
    }

    @Override
    public void onEntryLongClick(HistoryEntry e) {
        String opposite = Formatters.signed(-e.delta);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Undo this change?")
                .setMessage("This logs a correction of " + opposite + " for " + e.productName
                        + ". The original entry stays in History so there's always a record.")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("Undo", (d, w) -> vm.reverseChange(e, new InventoryRepository.Callback<Integer>() {
                    @Override
                    public void onSuccess(Integer newOnHand) {
                        snack("Correction logged · " + e.productName + " now " + Formatters.count(newOnHand));
                    }

                    @Override
                    public void onError(String message) {
                        snack(message);
                    }
                }))
                .show();
    }

    private void snack(String message) {
        if (isFinishing()) return;
        Snackbar.make(findViewById(R.id.root), message, Snackbar.LENGTH_LONG)
                .setAnchorView(bottomNav)
                .show();
    }
}
