package com.example.creset.data;

import androidx.annotation.NonNull;

public class Product {

    public String id = "";

    @NonNull
    public String name = "";

    public int reorderPoint;

    public int colorIndex;

    public long createdAt;

    public Product() {
    }

    public Product(String id, @NonNull String name, int reorderPoint, int colorIndex, long createdAt) {
        this.id = id;
        this.name = name;
        this.reorderPoint = reorderPoint;
        this.colorIndex = colorIndex;
        this.createdAt = createdAt;
    }
}
