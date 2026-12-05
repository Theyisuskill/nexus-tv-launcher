package dev.nexus.tvhome;

import android.content.Intent;
import android.graphics.Bitmap;

final class AppEntry {
    final String pkg;
    final String label;
    final Intent launch;
    Bitmap card;        // rounded banner at focused size
    Bitmap reflection;  // flipped, faded copy drawn under the card
    int color = 0xFF22E1FF;

    AppEntry(String pkg, String label, Intent launch) {
        this.pkg = pkg;
        this.label = label;
        this.launch = launch;
    }
}
