package com.example.creset.data;

import android.util.Log;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.creset.model.HistoryBuilder;
import com.example.creset.model.HistoryEntry;
import com.example.creset.model.StockCalculator;
import com.example.creset.model.StockRules;
import com.example.creset.util.CsvImporter;
import com.example.creset.util.ProductColors;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class InventoryRepository {

    public interface Callback<T> {
        void onSuccess(T result);

        void onError(String message);
    }

    public static class ImportSummary {
        public int created;
        public int adjusted;
        public int unchanged;
    }

    public static final String PRODUCTS = "products";
    public static final String CHANGES = "stockChanges";
    public static final String USERS = "users";
    private static final String TAG = "InventoryRepository";

    private static volatile InventoryRepository instance;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final MutableLiveData<List<ProductStock>> productStock = new MutableLiveData<>();
    private final MutableLiveData<List<HistoryEntry>> history = new MutableLiveData<>();

    private ListenerRegistration productsListener, changesListener;
    private List<Product> products = new ArrayList<>();
    private List<StockChange> changes = new ArrayList<>();
    private boolean productsLoaded, changesLoaded;

    private InventoryRepository() {
    }

    public static InventoryRepository getInstance() {
        if (instance == null) {
            synchronized (InventoryRepository.class) {
                if (instance == null) instance = new InventoryRepository();
            }
        }
        return instance;
    }

    public void start() {
        if (productsListener != null || !Session.isSignedIn()) return;
        productsListener = db.collection(PRODUCTS).addSnapshotListener((snap, e) -> {
            if (e != null || snap == null) {
                Log.w(TAG, "products listener failed", e);
                return;
            }
            products = toProducts(snap);
            productsLoaded = true;
            publish();
        });
        changesListener = db.collection(CHANGES).addSnapshotListener((snap, e) -> {
            if (e != null || snap == null) {
                Log.w(TAG, "stockChanges listener failed", e);
                return;
            }
            changes = toChanges(snap);
            changesLoaded = true;
            publish();
        });
    }

    public void stop() {
        if (productsListener != null) productsListener.remove();
        if (changesListener != null) changesListener.remove();
        productsListener = null;
        changesListener = null;
        products = new ArrayList<>();
        changes = new ArrayList<>();
        productsLoaded = false;
        changesLoaded = false;
        productStock.setValue(null);
        history.setValue(null);
    }

    private void publish() {
        if (!productsLoaded || !changesLoaded) return;
        productStock.setValue(StockCalculator.productStock(products, changes));
        history.setValue(HistoryBuilder.build(StockCalculator.joinOldestFirst(products, changes)));
    }

    public LiveData<List<ProductStock>> getProductStock() {
        return productStock;
    }

    public LiveData<List<HistoryEntry>> getHistory() {
        return history;
    }

    public List<ProductStock> fetchProductStockBlocking() throws Exception {
        List<Product> p = toProducts(Tasks.await(db.collection(PRODUCTS).get()));
        List<StockChange> c = toChanges(Tasks.await(db.collection(CHANGES).get()));
        return StockCalculator.productStock(p, c);
    }

    public void logChange(String productId, int delta, String reason, @Nullable String note,
                          Callback<Integer> callback) {
        FirebaseUser user = Session.user();
        if (user == null) {
            callback.onError("Please sign in again.");
            return;
        }
        if (delta == 0) {
            callback.onError("Quantity must be more than zero.");
            return;
        }
        int onHand = StockCalculator.onHand(productId, changes);
        if (onHand + delta < 0) {
            callback.onError("Only " + onHand + " units on hand — can't remove " + Math.abs(delta) + ".");
            return;
        }
        DocumentReference ref = db.collection(CHANGES).document();
        ref.set(changeData(productId, delta, reason, note, System.currentTimeMillis(), user))
                .addOnFailureListener(e -> callback.onError("Couldn't save: " + e.getMessage()));
        callback.onSuccess(onHand + delta);
    }

    public void reverseChange(HistoryEntry entry, Callback<Integer> callback) {
        String note = "Reverses " + (entry.delta > 0 ? "+" : "") + entry.delta + " (" + entry.reason + ")";
        logChange(entry.productId, -entry.delta, "Correction", note, callback);
    }

    public void addProduct(String name, int reorderPoint, int startingStock, Callback<String> callback) {
        FirebaseUser user = Session.user();
        String clean = name.trim();
        if (user == null) {
            callback.onError("Please sign in again.");
            return;
        }
        if (findByName(clean, null) != null) {
            callback.onError("A product called \"" + clean + "\" already exists.");
            return;
        }
        long now = System.currentTimeMillis();
        DocumentReference productRef = db.collection(PRODUCTS).document();
        WriteBatch batch = db.batch();
        batch.set(productRef, productData(clean, reorderPoint, products.size() % ProductColors.count(), now));
        if (startingStock > 0) {
            batch.set(db.collection(CHANGES).document(),
                    changeData(productRef.getId(), startingStock, "Opening count", null, now, user));
        }
        batch.commit().addOnFailureListener(e -> callback.onError("Couldn't add product: " + e.getMessage()));
        callback.onSuccess(productRef.getId());
    }

    public void updateProduct(String productId, String name, int reorderPoint, Callback<Void> callback) {
        String clean = name.trim();
        if (findByName(clean, productId) != null) {
            callback.onError("A product called \"" + clean + "\" already exists.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("name", clean);
        updates.put("reorderPoint", reorderPoint);
        db.collection(PRODUCTS).document(productId).update(updates)
                .addOnFailureListener(e -> callback.onError("Couldn't save: " + e.getMessage()));
        callback.onSuccess(null);
    }

    public void deleteProduct(String productId, Callback<Void> callback) {
        WriteBatch batch = db.batch();
        batch.delete(db.collection(PRODUCTS).document(productId));
        for (StockChange c : changes) {
            if (c.productId.equals(productId)) batch.delete(db.collection(CHANGES).document(c.id));
        }
        batch.commit().addOnFailureListener(e -> callback.onError("Couldn't delete: " + e.getMessage()));
        callback.onSuccess(null);
    }

    public void importRows(List<CsvImporter.Row> rows, Callback<ImportSummary> callback) {
        FirebaseUser user = Session.user();
        if (user == null) {
            callback.onError("Please sign in again.");
            return;
        }
        long now = System.currentTimeMillis();
        ImportSummary summary = new ImportSummary();
        WriteBatch batch = db.batch();
        int nextColor = products.size();

        for (CsvImporter.Row row : rows) {
            Product existing = findByName(row.name, null);
            String productId;
            int onHand;
            if (existing == null) {
                DocumentReference ref = db.collection(PRODUCTS).document();
                int reorder = row.reorderPoint != null ? row.reorderPoint : StockRules.DEFAULT_REORDER_POINT;
                batch.set(ref, productData(row.name.trim(), reorder, nextColor++ % ProductColors.count(), now));
                productId = ref.getId();
                onHand = 0;
                summary.created++;
            } else {
                productId = existing.id;
                onHand = StockCalculator.onHand(productId, changes);
                if (row.reorderPoint != null && row.reorderPoint != existing.reorderPoint) {
                    batch.update(db.collection(PRODUCTS).document(productId), "reorderPoint", row.reorderPoint);
                }
            }
            int delta = row.quantity - onHand;
            if (delta != 0) {
                batch.set(db.collection(CHANGES).document(),
                        changeData(productId, delta, "Imported from spreadsheet", null, now, user));
                summary.adjusted++;
            } else {
                summary.unchanged++;
            }
        }
        batch.commit().addOnFailureListener(e -> callback.onError("Import failed: " + e.getMessage()));
        callback.onSuccess(summary);
    }

    public void loadSampleData(Callback<Boolean> callback) {
        FirebaseUser user = Session.user();
        if (user == null) {
            callback.onError("Please sign in again.");
            return;
        }
        if (!products.isEmpty()) {
            callback.onSuccess(false);
            return;
        }
        long now = System.currentTimeMillis();
        int r = StockRules.DEFAULT_REORDER_POINT;
        WriteBatch batch = db.batch();
        String unflavored = addSampleProduct(batch, "Unflavored", r, 0, at(now, -15, 9, 0));
        String lemon = addSampleProduct(batch, "Lemon Lime", r, 1, at(now, -15, 9, 0));
        String tropical = addSampleProduct(batch, "Tropical", r, 2, at(now, -15, 9, 0));
        String berry = addSampleProduct(batch, "Mixed Berry", r, 3, at(now, -15, 9, 0));

        String prod = "Production run received";
        String order = "Order shipped";
        Object[][] log = {
                {unflavored, 1000, prod, "Batch #9", at(now, -14, 10, 0)},
                {berry, 800, prod, "Batch #9", at(now, -14, 10, 5)},
                {lemon, 1000, prod, "Batch #9", at(now, -14, 10, 10)},
                {tropical, 800, prod, "Batch #9", at(now, -13, 15, 30)},
                {unflavored, -180, order, null, at(now, -9, 11, 20)},
                {berry, -156, order, null, at(now, -9, 16, 45)},
                {lemon, -68, order, null, at(now, -8, 12, 10)},
                {tropical, -225, order, "Gym wholesale order", at(now, -7, 9, 40)},
                {unflavored, -156, order, null, at(now, -5, 13, 0)},
                {berry, -144, order, null, at(now, -5, 17, 25)},
                {berry, -6, "Damaged / write-off", "Cracked caps", at(now, -2, 9, 20)},
                {tropical, -60, order, null, at(now, -2, 11, 40)},
                {unflavored, 600, prod, "Batch #10", at(now, -2, 14, 15)},
                {berry, -36, "Event / sampling", "Campus rec center", at(now, -1, 13, 5)},
                {lemon, -72, order, null, at(now, -1, 16, 30)},
                {unflavored, -24, order, null, Math.min(now, at(now, 0, 8, 12))},
                {berry, -48, order, null, Math.min(now, at(now, 0, 10, 47))},
        };
        for (Object[] row : log) {
            batch.set(db.collection(CHANGES).document(), changeData((String) row[0], (Integer) row[1],
                    (String) row[2], (String) row[3], (Long) row[4], user));
        }
        batch.commit().addOnFailureListener(e -> callback.onError("Couldn't load sample data: " + e.getMessage()));
        callback.onSuccess(true);
    }

    private String addSampleProduct(WriteBatch batch, String name, int reorder, int color, long time) {
        DocumentReference ref = db.collection(PRODUCTS).document();
        batch.set(ref, productData(name, reorder, color, time));
        return ref.getId();
    }

    private static long at(long now, int dayOffset, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.add(Calendar.DAY_OF_YEAR, dayOffset);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static Map<String, Object> productData(String name, int reorderPoint, int colorIndex, long createdAt) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("reorderPoint", reorderPoint);
        m.put("colorIndex", colorIndex);
        m.put("createdAt", createdAt);
        return m;
    }

    private static Map<String, Object> changeData(String productId, int delta, String reason,
                                                  @Nullable String note, long createdAt, FirebaseUser user) {
        Map<String, Object> m = new HashMap<>();
        m.put("productId", productId);
        m.put("delta", delta);
        m.put("reason", reason);
        m.put("note", note == null || note.trim().isEmpty() ? null : note.trim());
        m.put("createdAt", createdAt);
        m.put("userId", user.getUid());
        m.put("userName", Session.fullName());
        return m;
    }

    private static List<Product> toProducts(QuerySnapshot snap) {
        List<Product> out = new ArrayList<>();
        for (DocumentSnapshot d : snap.getDocuments()) {
            Product p = new Product();
            p.id = d.getId();
            p.name = text(d.getString("name"));
            p.reorderPoint = whole(d.getLong("reorderPoint"), StockRules.DEFAULT_REORDER_POINT);
            p.colorIndex = whole(d.getLong("colorIndex"), 0);
            p.createdAt = number(d.getLong("createdAt"));
            out.add(p);
        }
        return out;
    }

    private static List<StockChange> toChanges(QuerySnapshot snap) {
        List<StockChange> out = new ArrayList<>();
        for (DocumentSnapshot d : snap.getDocuments()) {
            StockChange c = new StockChange();
            c.id = d.getId();
            c.productId = text(d.getString("productId"));
            c.delta = whole(d.getLong("delta"), 0);
            c.reason = text(d.getString("reason"));
            c.note = d.getString("note");
            c.createdAt = number(d.getLong("createdAt"));
            c.userId = text(d.getString("userId"));
            c.userName = text(d.getString("userName"));
            out.add(c);
        }
        return out;
    }

    private static String text(@Nullable String s) {
        return s == null ? "" : s;
    }

    private static int whole(@Nullable Long n, int fallback) {
        return n == null ? fallback : n.intValue();
    }

    private static long number(@Nullable Long n) {
        return n == null ? 0L : n;
    }

    @Nullable
    private Product findByName(String name, @Nullable String ignoreId) {
        String wanted = name.trim().toLowerCase(Locale.ROOT);
        for (Product p : products) {
            if (p.id.equals(ignoreId)) continue;
            if (p.name.trim().toLowerCase(Locale.ROOT).equals(wanted)) return p;
        }
        return null;
    }
}
