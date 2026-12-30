package com.stringlite.app;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Posts, comments and lists keep a copy of the name as it was. What is shown is the current name,
 * looked up by the permanent id, so renaming rewrites nothing. Each id is read once per app session.
 */
final class Names {
    private static final Map<String, Task<DocumentSnapshot>> known = new HashMap<>();

    static void user(String id, Consumer<String> show) {
        get("users", id, show);
    }

    static void library(String id, Consumer<String> show) {
        get("libraries", id, show);
    }

    /** Call after a rename or a sign-out. */
    static void forget() {
        known.clear();
    }

    private static void get(String collection, String id, Consumer<String> show) {
        if (id.isEmpty()) return;
        String key = collection + "/" + id;
        Task<DocumentSnapshot> t = known.get(key);
        if (t == null || (t.isComplete() && !t.isSuccessful())) {
            t = FirebaseFirestore.getInstance().collection(collection).document(id).get();
            known.put(key, t);
        }
        // If the lookup fails or the document is gone, the stored copy stays on screen.
        t.addOnSuccessListener(d -> {
            String name = d.getString("name");
            if (name != null) show.accept(name);
        });
    }
}
