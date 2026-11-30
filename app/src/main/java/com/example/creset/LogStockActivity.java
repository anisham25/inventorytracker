package com.example.creset;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.example.creset.data.InventoryRepository;
import com.example.creset.data.ProductStock;
import com.example.creset.model.StockRules;
import com.example.creset.ui.InventoryViewModel;
import com.example.creset.ui.ScreenSetup;
import com.example.creset.util.Formatters;
import com.example.creset.util.ProductColors;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

public class LogStockActivity extends AppCompatActivity {

    public static final String EXTRA_PRODUCT_ID = "productId";

    static final String[] IN_REASONS = {
            "Production run received", "Return / restock", "Count correction"};
    static final String[] OUT_REASONS = {
            "Order shipped", "Event / sampling", "Damaged / write-off", "Count correction"};

    private InventoryViewModel vm;
    private BottomNavigationView bottomNav;
    private List<ProductStock> products = new ArrayList<>();
    @Nullable
    private String selectedProductId = null;
    private boolean saving = false;

    private MaterialButton btnIn, btnOut, btnSave;
    private TextInputLayout productLayout;
    private MaterialAutoCompleteTextView productInput, reasonInput;
    private EditText qtyInput;
    private TextInputEditText noteInput;
    private TextView previewBefore, previewAfter, previewError, noProducts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ScreenSetup.edgeToEdge(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_log_stock);
        ScreenSetup.padForStatusBar(findViewById(R.id.root));

        vm = new ViewModelProvider(this).get(InventoryViewModel.class);
        bottomNav = ScreenSetup.setupBottomNav(this, R.id.nav_log);

        btnIn = findViewById(R.id.btn_stock_in);
        btnOut = findViewById(R.id.btn_stock_out);
        btnSave = findViewById(R.id.btn_save);
        productLayout = findViewById(R.id.product_layout);
        productInput = findViewById(R.id.product_input);
        reasonInput = findViewById(R.id.reason_input);
        qtyInput = findViewById(R.id.qty_input);
        noteInput = findViewById(R.id.note_input);
        previewBefore = findViewById(R.id.preview_before);
        previewAfter = findViewById(R.id.preview_after);
        previewError = findViewById(R.id.preview_error);
        noProducts = findViewById(R.id.no_products);

        selectedProductId = savedInstanceState != null
                ? savedInstanceState.getString(EXTRA_PRODUCT_ID)
                : getIntent().getStringExtra(EXTRA_PRODUCT_ID);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.log_scroll), (v, insets) -> {
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(0, 0, 0, ime.bottom);
            return insets;
        });

        btnIn.setOnClickListener(v -> setDirection(true, true));
        btnOut.setOnClickListener(v -> setDirection(false, true));
        setDirection(vm.isLogStockIn(), savedInstanceState == null);

        findViewById(R.id.btn_minus).setOnClickListener(v -> setQuantity(quantity() - 1));
        findViewById(R.id.btn_plus).setOnClickListener(v -> setQuantity(quantity() + 1));
        findViewById(R.id.btn_q24).setOnClickListener(v -> setQuantity(quantity() + 24));
        findViewById(R.id.btn_q100).setOnClickListener(v -> setQuantity(quantity() + 100));
        findViewById(R.id.btn_q500).setOnClickListener(v -> setQuantity(quantity() + 500));
        findViewById(R.id.btn_custom).setOnClickListener(v -> focusQuantity());
        findViewById(R.id.btn_close).setOnClickListener(v -> finish());

        qtyInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updatePreview();
            }
        });

        productInput.setOnItemClickListener((parent, v, position, id) -> {
            if (position < products.size()) selectProduct(products.get(position).product.id);
        });

        btnSave.setOnClickListener(v -> save());

        vm.getProducts().observe(this, list -> {
            if (list == null) return;
            products = list;
            onProductsChanged();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        ScreenSetup.markSelected(bottomNav, R.id.nav_log);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(EXTRA_PRODUCT_ID, selectedProductId);
    }

    private void onProductsChanged() {
        List<String> names = new ArrayList<>();
        for (ProductStock p : products) names.add(p.product.name);
        productInput.setSimpleItems(names.toArray(new String[0]));

        boolean none = products.isEmpty();
        noProducts.setVisibility(none ? View.VISIBLE : View.GONE);
        productLayout.setEnabled(!none);

        if (none) {
            selectedProductId = null;
            productInput.setText("", false);
        } else if (find(selectedProductId) == null) {
            selectedProductId = products.get(0).product.id;
        }
        showSelectedProduct();
        updatePreview();
    }

    private void selectProduct(String id) {
        selectedProductId = id;
        showSelectedProduct();
        updatePreview();
    }

    private void showSelectedProduct() {
        ProductStock p = find(selectedProductId);
        if (p == null) return;
        productInput.setText(p.product.name, false);
        productLayout.setStartIconTintList(ColorStateList.valueOf(ProductColors.bottle(p.product.colorIndex)));
    }

    @Nullable
    private ProductStock find(@Nullable String id) {
        if (id == null) return null;
        for (ProductStock p : products) if (p.product.id.equals(id)) return p;
        return null;
    }

    private void setDirection(boolean stockIn, boolean resetReason) {
        vm.setLogStockIn(stockIn);
        int active = ContextCompat.getColor(this, stockIn ? R.color.status_ok : R.color.status_low);
        int inactive = ContextCompat.getColor(this, R.color.creset_muted);
        int white = ContextCompat.getColor(this, R.color.creset_card);
        int clear = 0x00000000;

        styleSegment(btnIn, stockIn, stockIn ? active : inactive, white, clear);
        styleSegment(btnOut, !stockIn, !stockIn ? active : inactive, white, clear);

        String[] reasons = stockIn ? IN_REASONS : OUT_REASONS;
        reasonInput.setSimpleItems(reasons);
        if (resetReason || !contains(reasons, reasonInput.getText().toString())) {
            reasonInput.setText(reasons[0], false);
        }
        updatePreview();
    }

    private static void styleSegment(MaterialButton b, boolean selected, int fg, int white, int clear) {
        b.setBackgroundTintList(ColorStateList.valueOf(selected ? white : clear));
        b.setTextColor(fg);
        b.setIconTint(ColorStateList.valueOf(fg));
        b.setElevation(selected ? 2f : 0f);
    }

    private int quantity() {
        String s = qtyInput.getText().toString().trim();
        if (s.isEmpty()) return 0;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void setQuantity(int q) {
        q = Math.max(0, Math.min(999_999, q));
        qtyInput.setText(q == 0 ? "" : String.valueOf(q));
        qtyInput.setSelection(qtyInput.getText().length());
    }

    private void focusQuantity() {
        qtyInput.requestFocus();
        qtyInput.selectAll();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(qtyInput, 0);
    }

    private void updatePreview() {
        if (previewBefore == null) return;
        ProductStock p = find(selectedProductId);
        int q = quantity();

        if (p == null) {
            previewBefore.setText("—");
            previewAfter.setText("—");
            previewError.setVisibility(View.GONE);
            btnSave.setEnabled(false);
            return;
        }

        int before = p.onHand;
        int reorder = p.product.reorderPoint;
        int after = vm.isLogStockIn() ? before + q : before - q;

        previewBefore.setText(Formatters.count(before));
        previewBefore.setTextColor(statusColor(before, reorder));

        boolean tooMany = after < 0;
        if (tooMany) {
            previewAfter.setText("—");
            previewAfter.setTextColor(ContextCompat.getColor(this, R.color.status_low));
            previewError.setText("Only " + Formatters.count(before) + " units on hand");
            previewError.setVisibility(View.VISIBLE);
        } else {
            previewAfter.setText(Formatters.count(after));
            previewAfter.setTextColor(q == 0
                    ? ContextCompat.getColor(this, R.color.creset_muted)
                    : statusColor(after, reorder));
            if (q > 0 && !vm.isLogStockIn() && StockRules.needsAlert(after)) {
                previewError.setText("This takes " + p.product.name + " below "
                        + StockRules.ALERT_LEVEL + " units");
                previewError.setVisibility(View.VISIBLE);
            } else {
                previewError.setVisibility(View.GONE);
            }
        }
        btnSave.setEnabled(q > 0 && !tooMany && !saving);
    }

    private int statusColor(int onHand, int reorder) {
        switch (StockRules.statusFor(onHand, reorder)) {
            case OUT:
            case LOW:
                return ContextCompat.getColor(this, R.color.status_low);
            case NEAR:
                return ContextCompat.getColor(this, R.color.status_near);
            default:
                return ContextCompat.getColor(this, R.color.status_ok);
        }
    }

    private void save() {
        ProductStock p = find(selectedProductId);
        int q = quantity();
        if (p == null || q <= 0) return;

        boolean in = vm.isLogStockIn();
        int delta = in ? q : -q;
        String reason = reasonInput.getText().toString();
        if (reason.isEmpty()) reason = in ? IN_REASONS[0] : OUT_REASONS[0];
        String note = noteInput.getText() == null ? null : noteInput.getText().toString();
        String name = p.product.name;

        saving = true;
        btnSave.setEnabled(false);
        vm.logChange(p.product.id, delta, reason, note, new InventoryRepository.Callback<Integer>() {
            @Override
            public void onSuccess(Integer newOnHand) {
                saving = false;
                if (isFinishing()) return;
                hideKeyboard();
                resetForm();
                snack("Saved: " + Formatters.signed(delta) + " " + name
                        + " · now " + Formatters.count(newOnHand));
            }

            @Override
            public void onError(String message) {
                saving = false;
                if (isFinishing()) return;
                updatePreview();
                snack(message);
            }
        });
    }

    private void resetForm() {
        setQuantity(0);
        if (noteInput.getText() != null) noteInput.getText().clear();
        qtyInput.clearFocus();
        updatePreview();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        View focus = getCurrentFocus();
        if (imm != null && focus != null) imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    private void snack(String message) {
        Snackbar.make(findViewById(R.id.root), message, Snackbar.LENGTH_LONG)
                .setAnchorView(bottomNav)
                .show();
    }

    private static boolean contains(String[] arr, String value) {
        for (String s : arr) if (s.equals(value)) return true;
        return false;
    }
}
