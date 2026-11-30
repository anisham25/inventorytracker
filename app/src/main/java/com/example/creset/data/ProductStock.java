package com.example.creset.data;

import androidx.annotation.Nullable;

public class ProductStock {

    public Product product;

    public int onHand;

    @Nullable
    public Long lastChangeAt;

    public ProductStock() {
    }

    public ProductStock(Product product, int onHand, @Nullable Long lastChangeAt) {
        this.product = product;
        this.onHand = onHand;
        this.lastChangeAt = lastChangeAt;
    }
}
