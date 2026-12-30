package com.aalamstudio.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Animation ki list dikhata hai, download karta hai aur scene me lagata hai. */
public class AnimationLibrary {

    private static final String LIST_URL =
            "https://raw.githubusercontent.com/storeplayapp9123-cloud/Aalam-engine-/main/library.json";

    public interface Picker {
        void use(String file, boolean asPlayer);
    }

    public static void show(final Activity a, final File root, final Picker picker) {
        toast(a, "List aa rahi hai...");
        new Thread(() -> {
            try {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                fetch(LIST_URL, bytes);
                JSONArray items = new JSONArray(bytes.toString("UTF-8"));
                a.runOnUiThread(() -> list(a, root, items, picker));
            } catch (Exception e) {
                a.runOnUiThread(() -> toast(a, "List nahi aayi: " + e.getMessage()));
            }
        }).start();
    }

    private static void list(Activity a, File root, JSONArray items, Picker picker) {
        if (a.isFinishing()) return;
        final File dir = new File(root, "models");
        String[] names = new String[items.length()];
        for (int i = 0; i < names.length; i++) {
            JSONObject item = items.optJSONObject(i);
            boolean have = new File(dir, fileName(item)).isFile();
            names[i] = item.optString("name") + "\nAnimation  •  " + (have ? "Use karo" : "Download");
        }
        new AlertDialog.Builder(a)
                .setTitle("Animations")
                .setItems(names, (d, i) -> {
                    JSONObject item = items.optJSONObject(i);
                    File out = new File(dir, fileName(item));
                    if (out.isFile()) choose(a, out.getName(), picker);
                    else download(a, item.optString("url"), out);
                })
                .show();
    }

    private static void choose(Activity a, String file, Picker picker) {
        new AlertDialog.Builder(a)
                .setItems(new String[]{"Player par lagao", "Scene me object banao"},
                        (d, i) -> picker.use(file, i == 0))
                .show();
    }

    private static void download(Activity a, String url, File out) {
        toast(a, "Download ho raha hai...");
        new Thread(() -> {
            File part = new File(out.getPath() + ".part");
            try {
                out.getParentFile().mkdirs();
                try (OutputStream os = new FileOutputStream(part)) {
                    fetch(url, os);
                }
                if (!part.renameTo(out)) throw new IOException("file save nahi hui");
                a.runOnUiThread(() -> toast(a, "Download ho gaya"));
            } catch (Exception e) {
                part.delete();
                a.runOnUiThread(() -> toast(a, "Download fail: " + e.getMessage()));
            }
        }).start();
    }

    private static void fetch(String url, OutputStream out) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        try (InputStream in = c.getInputStream()) {
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
        } finally {
            c.disconnect();
        }
    }

    private static String fileName(JSONObject item) {
        String f = new File(item.optString("file")).getName();
        return f.endsWith(".glb") ? f : "invalid.glb";
    }

    private static void toast(Activity a, String text) {
        Toast.makeText(a, text, Toast.LENGTH_SHORT).show();
    }
}
