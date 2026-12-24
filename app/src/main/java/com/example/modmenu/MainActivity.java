package com.example.modmenu;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView info = new TextView(this);
        info.setText("\u265B MOD MENU \u265B\n\n"
                + "Aktifkan layanan \"Mod Menu\" di Aksesibilitas. "
                + "Menu melayang akan muncul otomatis.\n\n"
                + "Perintah script (JavaScript):\n"
                + "tap(x, y)\nhold(x, y, ms)\nswipe(x1, y1, x2, y2, ms)\n"
                + "sleep(ms)\nlog(\"teks\")");
        info.setTextColor(0xFFD4AF37);
        info.setTextSize(16);
        root.setBackgroundColor(0xFF0B0B0B);
        root.addView(info);

        Button open = new Button(this);
        open.setText("Buka pengaturan Aksesibilitas");
        open.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        open.setTextColor(0xFF0B0B0B);
        open.setBackgroundColor(0xFFD4AF37);
        root.addView(open);
        setContentView(root);
    }
}
