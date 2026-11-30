package com.example.creset.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class StockChange {

    public String id = "";

    public String productId = "";

    public int delta;

    @NonNull
    public String reason = "";

    @Nullable
    public String note;

    public long createdAt;

    public String userId = "";
    public String userName = "";

    public StockChange() {
    }

    public StockChange(String id, String productId, int delta, @NonNull String reason,
                       @Nullable String note, long createdAt, String userId, String userName) {
        this.id = id;
        this.productId = productId;
        this.delta = delta;
        this.reason = reason;
        this.note = note;
        this.createdAt = createdAt;
        this.userId = userId;
        this.userName = userName;
    }
}
