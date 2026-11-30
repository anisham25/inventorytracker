package com.example.creset;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.creset.data.InventoryRepository;
import com.example.creset.data.ProductStock;
import com.example.creset.data.Session;
import com.example.creset.model.StockRules;
import com.example.creset.ui.InventoryViewModel;
import com.example.creset.ui.ProductAdapter;
import com.example.creset.ui.ProductDialogs;
import com.example.creset.ui.ScreenSetup;
import com.example.creset.util.CsvImporter;
import com.example.creset.util.Formatters;
import com.example.creset.work.LowStockWorker;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity implements ProductAdapter.Listener {

    private InventoryViewModel vm;
    private ProductAdapter adapter;
    private BottomNavigationView bottomNav;
    private List<ProductStock> current = new ArrayList<>();

    private TextView welcomeText;
    private TextView totalUnits, totalCaption, lowCount, lowCaption, alertText, productsLabel;
    private View alertBanner, emptyState, summaryRow;
    private RecyclerView productList;

    private final ActivityResultLauncher<String[]> pickCsv =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onCsvPicked);

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ScreenSetup.edgeToEdge(this);
        super.onCreate(savedInstanceState);

        if (!Session.isSignedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);
        ScreenSetup.padForStatusBar(findViewById(R.id.root));

        vm = new ViewModelProvider(this).get(InventoryViewModel.class);
        bottomNav = ScreenSetup.setupBottomNav(this, R.id.nav_stock);

        welcomeText = findViewById(R.id.welcome_text);
        showWelcome();

        totalUnits = findViewById(R.id.total_units);
        totalCaption = findViewById(R.id.total_caption);
        lowCount = findViewById(R.id.low_count);
        lowCaption = findViewById(R.id.low_caption);
        alertBanner = findViewById(R.id.alert_banner);
        alertText = findViewById(R.id.alert_text);
        productsLabel = findViewById(R.id.products_label);
        emptyState = findViewById(R.id.empty_state);
        summaryRow = findViewById(R.id.summary_row);
        productList = findViewById(R.id.product_list);

        adapter = new ProductAdapter(this);
        productList.setLayoutManager(new LinearLayoutManager(this));
        productList.setAdapter(adapter);

        findViewById(R.id.fab_log).setOnClickListener(v ->
                startActivity(new Intent(this, LogStockActivity.class)));
        findViewById(R.id.btn_alerts).setOnClickListener(v -> runLowStockCheck());
        findViewById(R.id.btn_more).setOnClickListener(this::showMenu);
        findViewById(R.id.btn_empty_add).setOnClickListener(v -> ProductDialogs.showAdd(this, vm));
        findViewById(R.id.btn_empty_import).setOnClickListener(v -> startImport());
        findViewById(R.id.btn_empty_sample).setOnClickListener(v -> loadSample());

        vm.getProducts().observe(this, this::render);

        askForNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (bottomNav != null) ScreenSetup.markSelected(bottomNav, R.id.nav_stock);
    }

    private void showWelcome() {
        FirebaseUser user = Session.user();
        if (user == null) return;
        String profileName = user.getDisplayName();
        if (profileName != null && !profileName.trim().isEmpty()) {
            setWelcome(profileName);
            return;
        }
        welcomeText.setText(R.string.welcome_generic);
        FirebaseFirestore.getInstance().collection(InventoryRepository.USERS).document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    String name = doc.getString("name");
                    if (name != null && !name.trim().isEmpty()) saveName(name.trim());
                    else askForName();
                })
                .addOnFailureListener(e -> askForName());
    }

    private void setWelcome(String name) {
        welcomeText.setText(getString(R.string.welcome_name, Session.firstWord(name)));
    }

    private void askForName() {
        if (isFinishing()) return;
        View form = LayoutInflater.from(this).inflate(R.layout.dialog_name, null);
        TextInputLayout nameLayout = form.findViewById(R.id.name_layout);
        TextInputEditText nameInput = form.findViewById(R.id.name_input);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.ask_name_title)
                .setMessage(R.string.ask_name_body)
                .setView(form)
                .setCancelable(false)
                .setPositiveButton(R.string.save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText() == null ? "" : nameInput.getText().toString().trim();
            if (name.isEmpty()) {
                nameLayout.setError("Enter your name");
                return;
            }
            saveName(name);
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void saveName(String name) {
        FirebaseUser user = Session.user();
        if (user == null) return;
        setWelcome(name);
        user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(name).build());

        Map<String, Object> data = new HashMap<>();
        data.put("name", name);
        data.put("email", user.getEmail());
        FirebaseFirestore.getInstance().collection(InventoryRepository.USERS).document(user.getUid())
                .set(data, SetOptions.merge());
    }

    private void confirmSignOut() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sign_out)
                .setMessage("You'll need to sign in again to see the inventory.")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.sign_out, (d, w) -> {
                    vm.signOut();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .show();
    }

    private void render(@Nullable List<ProductStock> products) {
        if (products == null) return;
        current = products;
        adapter.submit(current);

        boolean empty = current.isEmpty();
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        productList.setVisibility(empty ? View.GONE : View.VISIBLE);
        productsLabel.setVisibility(empty ? View.GONE : View.VISIBLE);
        summaryRow.setVisibility(empty ? View.GONE : View.VISIBLE);

        int total = 0;
        List<ProductStock> low = new ArrayList<>();
        for (ProductStock p : current) {
            total += p.onHand;
            if (StockRules.needsReorder(p.onHand, p.product.reorderPoint)) low.add(p);
        }

        totalUnits.setText(Formatters.count(total));
        totalCaption.setText("units · " + current.size() + (current.size() == 1 ? " product" : " products"));
        lowCount.setText(String.valueOf(low.size()));
        lowCount.setTextColor(ContextCompat.getColor(this,
                low.isEmpty() ? R.color.creset_text : R.color.status_low));
        lowCaption.setText(low.isEmpty() ? "all stocked"
                : low.size() == 1 ? "needs a production run" : "need a production run");

        if (low.isEmpty()) {
            alertBanner.setVisibility(View.GONE);
        } else {
            alertBanner.setVisibility(View.VISIBLE);
            if (low.size() == 1) {
                ProductStock p = low.get(0);
                alertText.setText(p.onHand <= 0
                        ? p.product.name + " is out of stock"
                        : p.product.name + " is below the " + Formatters.count(p.product.reorderPoint)
                        + "-unit reorder point");
            } else {
                alertText.setText(low.size() + " products are below their reorder point");
            }
        }
    }

    @Override
    public void onProductClick(ProductStock item) {
        Intent intent = new Intent(this, LogStockActivity.class);
        intent.putExtra(LogStockActivity.EXTRA_PRODUCT_ID, item.product.id);
        startActivity(intent);
    }

    @Override
    public void onProductLongClick(ProductStock item) {
        ProductDialogs.showEdit(this, vm, item);
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.inflate(R.menu.dashboard_menu);
        menu.getMenu().findItem(R.id.action_sample).setVisible(current.isEmpty());
        menu.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_add_product) ProductDialogs.showAdd(this, vm);
            else if (id == R.id.action_import) startImport();
            else if (id == R.id.action_check_now) runLowStockCheck();
            else if (id == R.id.action_sample) loadSample();
            else if (id == R.id.action_sign_out) confirmSignOut();
            return true;
        });
        menu.show();
    }

    private void runLowStockCheck() {
        List<String> critical = new ArrayList<>();
        for (ProductStock p : current) {
            if (StockRules.needsAlert(p.onHand)) critical.add(p.product.name + " (" + p.onHand + ")");
        }
        if (critical.isEmpty()) {
            toast("All products are at or above " + StockRules.ALERT_LEVEL + " units — no alert needed.");
        } else {
            LowStockWorker.runNow(this);
            toast("Low-stock alert sent for " + String.join(", ", critical));
        }
    }

    private void loadSample() {
        vm.loadSampleData(new InventoryRepository.Callback<Boolean>() {
            @Override
            public void onSuccess(Boolean loaded) {
                toast(loaded ? "Sample data loaded" : "Sample data only loads into an empty inventory");
            }

            @Override
            public void onError(String message) {
                toast(message);
            }
        });
    }

    private void askForNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void startImport() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.import_csv)
                .setMessage("In Excel, open the inventory sheet and choose File → Save As → CSV. "
                        + "Then pick that file here.\n\nColumns: product name, units on hand, "
                        + "and (optional) reorder point. A header row is fine.\n\n"
                        + "Each product's count will be set to match the file, and the change "
                        + "is recorded in History.")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("Choose file", (d, w) -> pickCsv.launch(new String[]{
                        "text/csv", "text/comma-separated-values", "text/plain",
                        "application/csv", "application/vnd.ms-excel"}))
                .show();
    }

    private void onCsvPicked(@Nullable Uri uri) {
        if (uri == null) return;
        String text;
        try {
            text = readText(uri);
        } catch (Exception e) {
            toast("Couldn't read that file: " + e.getMessage());
            return;
        }
        CsvImporter.Result parsed = CsvImporter.parse(text);
        if (parsed.rows.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("No products found")
                    .setMessage("The file didn't contain any rows with a product name and a number."
                            + problemsText(parsed.problems)
                            + "\n\nIf it's an .xlsx file, save it as CSV from Excel first.")
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }

        StringBuilder preview = new StringBuilder();
        int shown = Math.min(parsed.rows.size(), 8);
        for (int i = 0; i < shown; i++) {
            CsvImporter.Row r = parsed.rows.get(i);
            preview.append("• ").append(r.name).append(": ").append(Formatters.count(r.quantity));
            if (r.reorderPoint != null) {
                preview.append(" (reorder at ").append(Formatters.count(r.reorderPoint)).append(")");
            }
            preview.append('\n');
        }
        if (parsed.rows.size() > shown) {
            preview.append("… and ").append(parsed.rows.size() - shown).append(" more\n");
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Import " + parsed.rows.size() + (parsed.rows.size() == 1 ? " product?" : " products?"))
                .setMessage(preview.toString().trim() + problemsText(parsed.problems))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("Import", (d, w) -> vm.importRows(parsed.rows,
                        new InventoryRepository.Callback<InventoryRepository.ImportSummary>() {
                            @Override
                            public void onSuccess(InventoryRepository.ImportSummary s) {
                                toast("Imported: " + s.created + " new, " + s.adjusted
                                        + " updated, " + s.unchanged + " already matched");
                            }

                            @Override
                            public void onError(String message) {
                                toast(message);
                            }
                        }))
                .show();
    }

    private String readText(Uri uri) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("file is empty");
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            int lines = 0;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
                if (++lines > 5000) break;
            }
            return sb.toString();
        }
    }

    private static String problemsText(List<String> problems) {
        if (problems.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("\n\nNotes:");
        int shown = Math.min(problems.size(), 5);
        for (int i = 0; i < shown; i++) sb.append("\n• ").append(problems.get(i));
        if (problems.size() > shown) sb.append("\n• … ").append(problems.size() - shown).append(" more");
        return sb.toString();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
