package com.stringlite.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** The phone's copy of whom I follow and what I joined, with no size limit. */
final class LinkStore extends SQLiteOpenHelper {
    static final int FOLLOWS = 0, JOINED = 1;

    LinkStore(Context c) {
        super(c, "links.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE link(owner TEXT, kind INTEGER, id TEXT, PRIMARY KEY(owner, kind, id))");
        db.execSQL("CREATE TABLE stamp(owner TEXT PRIMARY KEY, at INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int from, int to) { }

    boolean fresh(String owner, long age) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT at FROM stamp WHERE owner=?", new String[]{owner})) {
            return c.moveToFirst() && System.currentTimeMillis() - c.getLong(0) < age;
        }
    }

    List<String> ids(String owner, int kind) {
        List<String> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id FROM link WHERE owner=? AND kind=?",
                new String[]{owner, String.valueOf(kind)})) {
            while (c.moveToNext()) out.add(c.getString(0));
        }
        return out;
    }

    void save(String owner, List<String> follows, List<String> joined) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            clear(owner);
            put(db, owner, FOLLOWS, follows);
            put(db, owner, JOINED, joined);
            ContentValues v = new ContentValues();
            v.put("owner", owner);
            v.put("at", System.currentTimeMillis());
            db.insert("stamp", null, v);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void clear(String owner) {
        getWritableDatabase().delete("link", "owner=?", new String[]{owner});
        getWritableDatabase().delete("stamp", "owner=?", new String[]{owner});
    }

    private static void put(SQLiteDatabase db, String owner, int kind, List<String> ids) {
        ContentValues v = new ContentValues();
        v.put("owner", owner);
        v.put("kind", kind);
        for (String id : ids) {
            v.put("id", id);
            db.insertWithOnConflict("link", null, v, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }
}
