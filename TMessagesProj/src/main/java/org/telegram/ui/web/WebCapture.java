package org.telegram.ui.web;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import android.webkit.WebChromeClient.FileChooserParams;

final class WebCapture {
    private WebCapture() {
    }

    static String action(String[] types, int mode) {
        if (types == null || types.length != 1 || (mode != FileChooserParams.MODE_OPEN && mode != FileChooserParams.MODE_OPEN_MULTIPLE)) {
            return null;
        }
        if ("image/*".equalsIgnoreCase(types[0])) {
            return MediaStore.ACTION_IMAGE_CAPTURE;
        }
        if ("video/*".equalsIgnoreCase(types[0])) {
            return MediaStore.ACTION_VIDEO_CAPTURE;
        }
        return null;
    }

    static Intent intent(Intent picker, String action, Uri output, boolean direct) {
        Intent camera = new Intent(action);
        camera.putExtra(MediaStore.EXTRA_OUTPUT, output);
        camera.setClipData(ClipData.newRawUri(null, output));
        camera.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (direct) {
            return camera;
        }
        Intent chooser = Intent.createChooser(picker, null);
        chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{camera});
        return chooser;
    }

    static Uri[] results(int resultCode, Intent data, Uri captured) {
        if (resultCode != Activity.RESULT_OK) {
            return null;
        }
        // Camera apps can return RESULT_OK without an Intent when EXTRA_OUTPUT was supplied.
        if (captured != null) {
            return new Uri[]{captured};
        }
        if (data == null) {
            return null;
        }
        ClipData clip = data.getClipData();
        if (clip != null) {
            Uri[] results = new Uri[clip.getItemCount()];
            for (int i = 0; i < results.length; i++) {
                results[i] = clip.getItemAt(i).getUri();
            }
            return results;
        }
        return data.getData() == null ? null : new Uri[]{data.getData()};
    }
}
