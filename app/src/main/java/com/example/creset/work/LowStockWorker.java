package com.example.creset.work;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.creset.MainActivity;
import com.example.creset.R;
import com.example.creset.data.InventoryRepository;
import com.example.creset.data.ProductStock;
import com.example.creset.data.Session;
import com.example.creset.model.StockRules;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class LowStockWorker extends Worker {

    public static final String CHANNEL_ID = "low_stock";
    private static final String DAILY_WORK = "daily-low-stock-check";
    private static final int NOTIFICATION_ID = 1001;

    public LowStockWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        if (!Session.isSignedIn()) return Result.success();
        List<ProductStock> all;
        try {
            all = InventoryRepository.getInstance().fetchProductStockBlocking();
        } catch (Exception e) {
            return Result.retry();
        }
        List<ProductStock> critical = new ArrayList<>();
        for (ProductStock p : all) {
            if (StockRules.needsAlert(p.onHand)) critical.add(p);
        }
        if (!critical.isEmpty()) notify(getApplicationContext(), critical);
        return Result.success();
    }

    public static void scheduleDaily(Context context) {
        PeriodicWorkRequest request =
                new PeriodicWorkRequest.Builder(LowStockWorker.class, 1, TimeUnit.DAYS).build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                DAILY_WORK, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    public static void runNow(Context context) {
        WorkManager.getInstance(context).enqueue(OneTimeWorkRequest.from(LowStockWorker.class));
    }

    public static void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(context.getString(R.string.channel_description));
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm != null) nm.createNotificationChannel(channel);
    }

    static void notify(Context context, List<ProductStock> critical) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        String title;
        String text;
        if (critical.size() == 1) {
            ProductStock p = critical.get(0);
            title = "Low stock: " + p.product.name;
            text = p.onHand <= 0 ? "Out of stock — time to start a production run."
                    : "Only " + p.onHand + " units left — time to start a production run.";
        } else {
            title = critical.size() + " products are low on stock";
            text = "Each is under " + StockRules.ALERT_LEVEL + " units.";
        }

        NotificationCompat.InboxStyle inbox = new NotificationCompat.InboxStyle();
        for (ProductStock p : critical) inbox.addLine(p.product.name + ": " + p.onHand + " units");

        Intent open = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.creset_primary))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(critical.size() > 1 ? inbox : new NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(tap)
                .setAutoCancel(true);

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, b.build());
    }
}
