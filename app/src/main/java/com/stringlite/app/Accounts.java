package com.stringlite.app;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

/**
 * Several accounts signed in on one phone. Each has its own FirebaseApp, so Firebase keeps every
 * session and cache apart and no password is ever stored here. Slot 0 is the default app, which
 * keeps whoever was signed in before this feature signed in.
 */
final class Accounts {
    static final int MAX = 5;
    private static Context context;

    static void init(Context c) {
        context = c.getApplicationContext();
    }

    private static SharedPreferences prefs() {
        return context.getSharedPreferences("accounts", Context.MODE_PRIVATE);
    }

    static int current() {
        return prefs().getInt("current", 0);
    }

    static void use(int slot) {
        prefs().edit().putInt("current", slot).commit();
    }

    private static FirebaseApp app(int slot) {
        if (slot == 0) return FirebaseApp.getInstance();
        String name = "account" + slot;
        for (FirebaseApp a : FirebaseApp.getApps(context)) {
            if (a.getName().equals(name)) return a;
        }
        return FirebaseApp.initializeApp(context, FirebaseApp.getInstance().getOptions(), name);
    }

    static FirebaseAuth auth() {
        return auth(current());
    }

    static FirebaseAuth auth(int slot) {
        return FirebaseAuth.getInstance(app(slot));
    }

    static FirebaseFirestore db() {
        return db(current());
    }

    static FirebaseFirestore db(int slot) {
        return FirebaseFirestore.getInstance(app(slot));
    }

    /** Records who is signed in on the current slot, for the list of accounts. */
    static void remember(String name, String mail) {
        int slot = current();
        SharedPreferences.Editor e = prefs().edit().putString("mail" + slot, mail);
        if (!name.isEmpty()) e.putString("name" + slot, name);
        e.apply();
        // The same account added twice keeps only the place in use now.
        for (int other : saved()) {
            if (other != slot && mail.equals(prefs().getString("mail" + other, ""))) {
                FirebaseAuth.getInstance(app(other)).signOut();
                forget(other);
            }
        }
    }

    static void forgetCurrent() {
        forget(current());
    }

    private static void forget(int slot) {
        prefs().edit().remove("mail" + slot).remove("name" + slot).commit();
    }

    static List<Integer> saved() {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < MAX; i++) {
            if (prefs().contains("mail" + i)) slots.add(i);
        }
        return slots;
    }

    static String label(int slot) {
        String name = prefs().getString("name" + slot, ""), mail = prefs().getString("mail" + slot, "");
        return name.isEmpty() ? mail : name + "\n" + mail;
    }

    /** An empty slot for a new account, or -1 when all are taken. */
    static int free() {
        List<Integer> used = saved();
        for (int i = 0; i < MAX; i++) {
            if (!used.contains(i)) return i;
        }
        return -1;
    }
}
