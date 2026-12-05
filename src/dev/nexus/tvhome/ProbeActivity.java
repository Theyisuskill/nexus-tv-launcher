package dev.nexus.tvhome;

import android.app.Activity;
import android.os.Bundle;

/** Invisible and gone at once: closing it makes the window underneath report itself to HomeRedirectService. */
public final class ProbeActivity extends Activity {
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        finish();
        overridePendingTransition(0, 0);
    }
}
