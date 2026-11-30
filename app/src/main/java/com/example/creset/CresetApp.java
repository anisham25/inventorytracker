package com.example.creset;

import android.app.Application;

import com.example.creset.work.LowStockWorker;

public class CresetApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        LowStockWorker.createChannel(this);
        LowStockWorker.scheduleDaily(this);
    }
}
