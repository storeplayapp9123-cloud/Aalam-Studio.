package com.aalamstudio.app;

import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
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
    private LinearLayout list;
    private FrameLayout playing;
    private View playingCover;
    private final java.util.Map<String, Bitmap> thumbs = new java.util.HashMap<>();
    private final java.util.concurrent.ExecutorService loader =
            java.util.concurrent.Executors.newFixedThreadPool(2);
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

        list = column();
        ScrollView feed = new ScrollView(this);
        feed.addView(list);
        page.addView(feed, new LinearLayout.LayoutParams(-1, 0, 1));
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
        stopVideo();
        list.removeAllViews();
        String q = search.getText().toString().toLowerCase();
        LinearLayout row = null;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null || !item.optString("name").toLowerCase().contains(q)) continue;
            if (row == null || row.getChildCount() == 2) {
                row = new LinearLayout(this);
                list.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            row.addView(card(item), cardSize());
        }
        if (row == null) text(list, "Kuch nahi mila");
        else if (row.getChildCount() == 1) row.addView(new View(this), cardSize());
    }

    private LinearLayout.LayoutParams cardSize() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMargins(12, 12, 12, 12);
        return p;
    }

    private LinearLayout card(JSONObject item) {
        LinearLayout card = column();
        card.setBackgroundColor(0xFF2A3038);

        int height = (getResources().getDisplayMetrics().widthPixels / 2) * 9 / 16;
        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF000000);
        card.addView(screen, new LinearLayout.LayoutParams(-1, height));

        FrameLayout cover = new FrameLayout(this);
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cover.addView(image, new FrameLayout.LayoutParams(-1, -1));
        TextView play = new TextView(this);
        play.setText("\u25B6");
        play.setTextSize(36);
        play.setTextColor(0xFFFFFFFF);
        play.setShadowLayer(8, 0, 0, 0xFF000000);
        cover.addView(play, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        screen.addView(cover, new FrameLayout.LayoutParams(-1, -1));

        String preview = item.optString("preview").trim();
        screen.setOnClickListener(v -> play(screen, cover, preview));
        loadThumb(preview, image);

        TextView name = text(card, item.optString("name").replace('_', ' '));
        name.setTextSize(16);

        Button get = new Button(this);
        get.setText(kind.equals("audio") ? "Download" : "Download aur player par lagao");
        get.setOnClickListener(v -> download(item, get));
        card.addView(get);
        return card;
    }

    private void play(FrameLayout screen, View cover, String preview) {
        if (playing == screen) {
            stopVideo();
            return;
        }
        stopVideo();
        if (!preview.startsWith("http")) {
            Toast.makeText(this, "Preview nahi hai", Toast.LENGTH_SHORT).show();
            return;
        }
        VideoView video = new VideoView(this);
        screen.addView(video, 0, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        playing = screen;
        playingCover = cover;
        video.setOnPreparedListener(p -> {
            p.setLooping(true);
            cover.setVisibility(View.INVISIBLE);
            video.start();
        });
        video.setOnErrorListener((p, what, extra) -> {
            stopVideo();
            Toast.makeText(this, "Preview nahi chala", Toast.LENGTH_SHORT).show();
            return true;
        });
        video.setVideoURI(Uri.parse(preview));
    }

    private void stopVideo() {
        if (playing == null) return;
        View v = playing.getChildAt(0);
        if (v instanceof VideoView) {
            ((VideoView) v).stopPlayback();
            playing.removeView(v);
        }
        playingCover.setVisibility(View.VISIBLE);
        playing = null;
        playingCover = null;
    }

    private void loadThumb(String url, ImageView image) {
        if (!url.startsWith("http")) return;
        Bitmap cached = thumbs.get(url);
        if (cached != null) {
            image.setImageBitmap(cached);
            return;
        }
        loader.execute(() -> {
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(url, new java.util.HashMap<String, String>());
                Bitmap frame = r.getFrameAtTime(0);
                if (frame != null) runOnUiThread(() -> {
                    thumbs.put(url, frame);
                    image.setImageBitmap(frame);
                });
            } catch (Exception ignored) {
            } finally {
                try { r.release(); } catch (Exception ignored) { }
            }
        });
    }

    @Override
    protected void onPause() {
        stopVideo();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        loader.shutdownNow();
        super.onDestroy();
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
                JSONObject player = scene.optJSONObject("player");
                if (player == null) player = new JSONObject();
                String clip = item.getString("name");
                String lower = clip.toLowerCase();
                String slot = lower.contains("idle") ? "idle" : lower.contains("jump") ? "jump" : "walk";
                scene.put("player", player.put("model", name).put(slot, clip));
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
