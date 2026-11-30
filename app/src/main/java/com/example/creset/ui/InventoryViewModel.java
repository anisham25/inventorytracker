package com.example.creset.ui;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.example.creset.data.InventoryRepository;
import com.example.creset.data.ProductStock;
import com.example.creset.model.HistoryEntry;
import com.example.creset.model.HistoryFilter;
import com.example.creset.model.HistoryFilter.Direction;
import com.example.creset.util.CsvImporter;
import com.google.firebase.auth.FirebaseAuth;

import java.util.List;

public class InventoryViewModel extends ViewModel {

    private final InventoryRepository repo;
    private final MediatorLiveData<List<HistoryEntry>> filteredHistory = new MediatorLiveData<>();

    private Direction direction = Direction.ALL;
    private int rangeDays = 7;
    @Nullable
    private String productFilter = null;

    private boolean logStockIn = true;

    public InventoryViewModel() {
        repo = InventoryRepository.getInstance();
        repo.start();
        filteredHistory.addSource(repo.getHistory(), list -> applyHistoryFilters());
    }

    public void signOut() {
        repo.stop();
        FirebaseAuth.getInstance().signOut();
    }

    public LiveData<List<ProductStock>> getProducts() {
        return repo.getProductStock();
    }

    public void addProduct(String name, int reorderPoint, int startingStock,
                           InventoryRepository.Callback<String> cb) {
        repo.addProduct(name, reorderPoint, startingStock, cb);
    }

    public void updateProduct(String id, String name, int reorderPoint, InventoryRepository.Callback<Void> cb) {
        repo.updateProduct(id, name, reorderPoint, cb);
    }

    public void deleteProduct(String id, InventoryRepository.Callback<Void> cb) {
        repo.deleteProduct(id, cb);
    }

    public void importRows(List<CsvImporter.Row> rows, InventoryRepository.Callback<InventoryRepository.ImportSummary> cb) {
        repo.importRows(rows, cb);
    }

    public void loadSampleData(InventoryRepository.Callback<Boolean> cb) {
        repo.loadSampleData(cb);
    }

    public boolean isLogStockIn() {
        return logStockIn;
    }

    public void setLogStockIn(boolean stockIn) {
        logStockIn = stockIn;
    }

    public void logChange(String productId, int delta, String reason, @Nullable String note,
                          InventoryRepository.Callback<Integer> cb) {
        repo.logChange(productId, delta, reason, note, cb);
    }

    public LiveData<List<HistoryEntry>> getFilteredHistory() {
        return filteredHistory;
    }

    public Direction getDirection() {
        return direction;
    }

    public int getRangeDays() {
        return rangeDays;
    }

    @Nullable
    public String getProductFilter() {
        return productFilter;
    }

    public void setDirection(Direction d) {
        direction = d;
        applyHistoryFilters();
    }

    public void setRangeDays(int days) {
        rangeDays = days;
        applyHistoryFilters();
    }

    public void setProductFilter(@Nullable String productId) {
        productFilter = productId;
        applyHistoryFilters();
    }

    public void reverseChange(HistoryEntry entry, InventoryRepository.Callback<Integer> cb) {
        repo.reverseChange(entry, cb);
    }

    private void applyHistoryFilters() {
        List<HistoryEntry> all = repo.getHistory().getValue();
        if (all == null) return;
        filteredHistory.setValue(HistoryFilter.apply(all, direction, rangeDays, productFilter,
                System.currentTimeMillis()));
    }
}
