package com.stringlite.app;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

/** Reads a query of any length, a page at a time. */
final class Pager {
    private static final int STEP = 500;

    static Task<List<DocumentSnapshot>> all(Query q) {
        return next(q.orderBy(FieldPath.documentId()), null, new ArrayList<>());
    }

    private static Task<List<DocumentSnapshot>> next(Query q, DocumentSnapshot after, List<DocumentSnapshot> got) {
        Query step = after == null ? q : q.startAfter(after);
        return step.limit(STEP).get().continueWithTask(t -> {
            if (!t.isSuccessful()) return Tasks.forException(t.getException());
            List<DocumentSnapshot> page = t.getResult().getDocuments();
            got.addAll(page);
            return page.size() < STEP ? Tasks.forResult(got) : next(q, page.get(STEP - 1), got);
        });
    }
}
