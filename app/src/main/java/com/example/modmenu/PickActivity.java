package com.example.modmenu;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

/** Activity tembus pandang untuk memilih folder script. */
public class PickActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state == null) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 1);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        Uri folder = result == RESULT_OK && data != null ? data.getData() : null;
        if (folder != null) {
            getContentResolver().takePersistableUriPermission(folder,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        if (MenuService.instance != null) MenuService.instance.picked(folder);
        finish();
    }
}
