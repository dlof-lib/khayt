package com.stringlite.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.firestore.FirebaseFirestoreException;

/** Watches the connection, shows a strip while it is gone and words errors simply. */
final class Net {
    final TextView banner;
    private final ConnectivityManager manager;
    private final ConnectivityManager.NetworkCallback callback;
    boolean online;

    Net(Activity a, Runnable back) {
        banner = Ui.text(a, "لا يوجد اتصال بالإنترنت. يظهر لك المحفوظ على الهاتف", 13, true);
        banner.setGravity(Gravity.CENTER);
        banner.setTextColor(Color.WHITE);
        banner.setBackgroundColor(Color.rgb(179, 38, 30));
        manager = (ConnectivityManager) a.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network now = manager.getActiveNetwork();
        online = now != null && works(manager.getNetworkCapabilities(now));
        banner.setVisibility(online ? View.GONE : View.VISIBLE);
        callback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onCapabilitiesChanged(Network n, NetworkCapabilities c) {
                a.runOnUiThread(() -> set(works(c), back));
            }

            @Override
            public void onLost(Network n) {
                a.runOnUiThread(() -> set(false, back));
            }
        };
        manager.registerDefaultNetworkCallback(callback);
    }

    private static boolean works(NetworkCapabilities c) {
        return c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private void set(boolean on, Runnable back) {
        boolean returned = on && !online;
        online = on;
        banner.setVisibility(on ? View.GONE : View.VISIBLE);
        if (returned) back.run();
    }

    void stop() {
        manager.unregisterNetworkCallback(callback);
    }

    static String explain(Exception e) {
        if (e instanceof FirebaseNetworkException) return "تحقق من اتصالك بالإنترنت ثم أعد المحاولة";
        if (e instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) e).getCode()) {
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED:
                    return "تعذر الوصول إلى الخادم. تحقق من الإنترنت ثم أعد المحاولة";
                case PERMISSION_DENIED:
                    return "هذا الإجراء غير مسموح";
                case RESOURCE_EXHAUSTED:
                    return "الخدمة مزدحمة الآن. حاول لاحقاً";
                case NOT_FOUND:
                    return "المحتوى لم يعد موجوداً";
                default:
                    break;
            }
        }
        return "تعذر التنفيذ: " + e.getLocalizedMessage();
    }
}
