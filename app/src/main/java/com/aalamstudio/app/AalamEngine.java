package com.aalamstudio.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.DataInputStream;
import java.io.FileInputStream;

/** Aalam Studio aur Aalam Game Engine ke beech ka connection. */
public final class AalamEngine {

    public static final String PACKAGE = "com.aalamstudio.engine";
    public static final String ACTION = "com.aalamstudio.engine.RUN";

    private static final String DEFAULT_SCENE =
            "{\n" +
            "  \"objects\": [\n" +
            "    {\"type\": \"cube\", \"position\": [0, 0, 0], \"size\": [1, 1, 1], \"color\": \"#D4AF37\"}\n" +
            "  ]\n" +
            "}\n";

    private AalamEngine() {}

    public static void markProject(Context c, String name, boolean is3d) {
        c.getSharedPreferences("aalam_project_meta", Context.MODE_PRIVATE)
                .edit().putBoolean(name + "::engine3d", is3d).apply();
    }

    public static boolean isEngineProject(Context c, String name) {
        return c.getSharedPreferences("aalam_project_meta", Context.MODE_PRIVATE)
                .getBoolean(name + "::engine3d", false);
    }

    public static void ensureScene(File root) {
        File scene = new File(root, "scene.json");
        if (scene.exists()) return;
        try (OutputStream os = new FileOutputStream(scene)) {
            os.write(DEFAULT_SCENE.getBytes("UTF-8"));
        } catch (Exception ignored) { }
    }

    /** scene.json check karke engine ko bhejta hai. Build log ka message lautata hai. */
    public static String run(Activity a, File root) {
        try {
            File scene = new File(root, "scene.json");
            byte[] data = new byte[(int) scene.length()];
            try (DataInputStream in = new DataInputStream(new FileInputStream(scene))) {
                in.readFully(data);
            }
            new JSONObject(new String(data, "UTF-8")).getJSONArray("objects");

            // asc folder FileProvider me pehle se allowed hai
            File dir = new File(a.getExternalFilesDir(null), "asc");
            dir.mkdirs();
            File copy = new File(dir, "scene.json");
            try (OutputStream os = new FileOutputStream(copy)) {
                os.write(data);
            }
            Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".fileprovider", copy);

            Intent i = new Intent(ACTION);
            i.setPackage(PACKAGE);
            i.setDataAndType(uri, "application/json");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(i);
            return "▶ Scene Aalam Game Engine ko bhej diya";
        } catch (android.content.ActivityNotFoundException e) {
            return "❌ Aalam Game Engine install nahi hai";
        } catch (Exception e) {
            return "❌ scene.json me galti: " + e.getMessage();
        }
    }
}
