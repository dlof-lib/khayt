package com.stringlite.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** "خيط" in the menu of selected text in other apps: hands the words to the compose screen. */
public class ShareTextActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CharSequence t = getIntent().getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        if (t != null) {
            startActivity(new Intent(this, MainActivity.class).setAction(Intent.ACTION_SEND)
                    .setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.toString())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
    }
}
