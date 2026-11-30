package com.example.creset.data;

import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public final class Session {

    private Session() {
    }

    @Nullable
    public static FirebaseUser user() {
        return FirebaseAuth.getInstance().getCurrentUser();
    }

    public static boolean isSignedIn() {
        return user() != null;
    }

    public static String fullName() {
        FirebaseUser u = user();
        if (u == null) return "Unknown";
        String name = u.getDisplayName();
        if (name != null && !name.trim().isEmpty()) return name.trim();
        String email = u.getEmail();
        if (email != null && email.contains("@")) return email.substring(0, email.indexOf('@'));
        return "Unknown";
    }

    public static String firstName() {
        return firstWord(fullName());
    }

    public static String firstWord(String name) {
        String trimmed = name == null ? "" : name.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }
}
