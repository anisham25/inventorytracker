package com.example.creset.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.view.View;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.creset.HistoryActivity;
import com.example.creset.LogStockActivity;
import com.example.creset.MainActivity;
import com.example.creset.R;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public final class ScreenSetup {

    private ScreenSetup() {
    }

    public static void edgeToEdge(ComponentActivity activity) {
        EdgeToEdge.enable(activity,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT));
    }

    public static void padForStatusBar(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });
    }

    public static BottomNavigationView setupBottomNav(Activity activity, int currentItem) {
        BottomNavigationView nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(currentItem);
        nav.setOnItemSelectedListener(item -> {
            if (item.getItemId() != currentItem) {
                open(activity, item.getItemId(), currentItem);
            }
            return true;
        });
        return nav;
    }

    public static void markSelected(BottomNavigationView nav, int currentItem) {
        nav.getMenu().findItem(currentItem).setChecked(true);
    }

    private static void open(Activity from, int targetItem, int currentItem) {
        Intent intent;
        if (targetItem == R.id.nav_log) {
            intent = new Intent(from, LogStockActivity.class);
        } else if (targetItem == R.id.nav_history) {
            intent = new Intent(from, HistoryActivity.class);
        } else {
            intent = new Intent(from, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        from.startActivity(intent);
        if (currentItem != R.id.nav_stock) {
            from.finish();
        }
    }
}
