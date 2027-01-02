package com.aalamstudio.app;

import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** YouTube jaisi animation library: search, preview (awaaz + timeline), download. */
public class AnimationScreenActivity extends DesktopActivity {
    static final String BASE =
            "https://raw.githubusercontent.com/storeplayapp9123-cloud/Aalam-Studio./main/";
    private String kind;

    private File root;
    private JSONArray items = new JSONArray();
    private LinearLayout list, detail;
    private EditText search;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new File(getIntent().getStringExtra("root"));
        kind = getIntent().getStringExtra("kind");

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xFF1D2229);
        search = new EditText(this);
        search.setHint(kind + " me search karo");
        search.setSingleLine(true);
        search.setTextColor(0xFFFFFFFF);
        search.setHintTextColor(0xFF888888);
        page.addView(search);

        LinearLayout body = new LinearLayout(this);
        list = column();
        detail = column();
        ScrollView left = new ScrollView(this);
        left.addView(list);
        ScrollView right = new ScrollView(this);
        right.addView(detail);
        body.addView(left, new LinearLayout.LayoutParams(0, -1, 1));
        body.addView(right, new LinearLayout.LayoutParams(0, -1, 2));
        page.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { show(); }
            public void afterTextChanged(Editable e) { }
        });
        loadCatalog();
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(LinearLayout parent, String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(0xFFE0E0E0);
        t.setPadding(20, 20, 20, 20);
        parent.addView(t);
        return t;
    }

    private void loadCatalog() {
        text(list, "Load ho raha hai...");
        new Thread(() -> {
            try (InputStream in = new URL(BASE + kind + ".json").openStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                JSONArray a = new JSONArray(out.toString("UTF-8"));
                runOnUiThread(() -> { items = a; show(); });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    list.removeAllViews();
                    text(list, "List nahi mili: " + e.getMessage());
                });
            }
        }).start();
    }

    private void show() {
        list.removeAllViews();
        String q = search.getText().toString().toLowerCase();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null || !item.optString("name").toLowerCase().contains(q)) continue;
            text(list, "▶  " + item.optString("name")).setOnClickListener(v -> open(item));
        }
        if (list.getChildCount() == 0) text(list, "Kuch nahi mila");
    }

    private void open(JSONObject item) {
        detail.removeAllViews();
        text(detail, item.optString("name"));
        String preview = item.optString("preview").trim();
        if (preview.startsWith("http")) {
            VideoView video = new VideoView(this);
            detail.addView(video, new LinearLayout.LayoutParams(-1,
                    getResources().getDisplayMetrics().heightPixels / 2));
            MediaController controls = new MediaController(this);
            controls.setAnchorView(video);
            video.setMediaController(controls);
            video.setOnPreparedListener(p -> {
                p.setLooping(true);
                video.start();
                controls.show(0);
            });
            video.setOnErrorListener((p, what, extra) -> {
                video.setVisibility(android.view.View.GONE);
                Toast.makeText(this, "Preview nahi chala", Toast.LENGTH_SHORT).show();
                return true;
            });
            video.setVideoURI(Uri.parse(preview));
        } else {
            text(detail, "Preview nahi hai");
        }
        Button get = new Button(this);
        get.setText(kind.equals("audio") ? "Download" : "Download aur scene me jodo");
        get.setOnClickListener(v -> download(item, get));
        detail.addView(get);
    }

    private void download(JSONObject item, Button button) {
        button.setEnabled(false);
        button.setText("Download ho raha hai...");
        new Thread(() -> {
            String result;
            try {
                String name = new File(item.getString("file")).getName();
                File dir = new File(root, kind.equals("audio") ? "sounds" : "models");
                dir.mkdirs();
                try (InputStream in = new URL(item.getString("url")).openStream()) {
                    Files.copy(in, new File(dir, name).toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                if (!kind.equals("audio")) {
                File file = new File(root, "scene.json");
                JSONObject scene = new JSONObject(new String(Files.readAllBytes(file.toPath()), "UTF-8"));
                scene.getJSONArray("objects").put(new JSONObject()
                        .put("type", "model").put("file", name)
                        .put("position", new JSONArray().put(0).put(0).put(0))
                        .put("size", new JSONArray().put(1).put(1).put(1)));
                Files.write(file.toPath(), scene.toString(2).getBytes("UTF-8"));
                }
                result = "Ho gaya";
            } catch (Exception e) {
                result = "Fail: " + e.getMessage();
            }
            String done = result;
            runOnUiThread(() -> {
                button.setText(done);
                button.setEnabled(true);
            });
        }).start();
    }
}
