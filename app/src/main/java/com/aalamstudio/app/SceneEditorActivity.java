package com.aalamstudio.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.DataInputStream;
import java.io.OutputStream;

/** 3D scene editor: upar se dikhne wala naksha + properties. scene.json likhta hai. */
public class SceneEditorActivity extends DesktopActivity {

    public static final String EXTRA_ROOT = "root";
    private static final String[] COLORS = {"#D4AF37", "#3B82F6", "#EF4444", "#22C55E", "#FFFFFF", "#8B5CF6"};

    private File root;
    private JSONObject scene;
    private JSONArray objects;
    private int selected = -1;
    private LinearLayout list, props;
    private MapView map;
    private View leftPane, rightPane;
    private final java.util.ArrayDeque<String> undo = new java.util.ArrayDeque<>(), redo = new java.util.ArrayDeque<>();
    private View chrome;
    private BottomPanel bottom;
    private int tool = 0;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new File(getIntent().getStringExtra(EXTRA_ROOT));
        if (!load()) {
            Toast.makeText(this, "scene.json me galti hai, pehle theek karo", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        LinearLayout page = column();
        page.setBackgroundColor(0xFF12151F);

        LinearLayout left = column();
        list = column();
        left.addView(list);

        map = new MapView(this);
        props = column();

        LinearLayout center = column();
        center.addView(map, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout body = new LinearLayout(this);
        body.addView(leftPane = scroll(left), new LinearLayout.LayoutParams(0, -1, 312f));
        body.addView(center, new LinearLayout.LayoutParams(0, -1, 1023f));
        body.addView(rightPane = scroll(props), new LinearLayout.LayoutParams(0, -1, 337f));

        page.addView(chrome = new Chrome(this), new LinearLayout.LayoutParams(-1, -2));
        page.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        page.addView(bottom = new BottomPanel(this), new LinearLayout.LayoutParams(-1, -2));
        setContentView(page);
        selectTool(0);
        refresh();
    }

    void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
        if (bottom != null) bottom.log(text);
    }

    // BottomPanel ke liye
    File root() { return root; }
    JSONObject scene() { return scene; }
    JSONObject current() { return selected < 0 ? null : objects.optJSONObject(selected); }
    void commit() { refresh(); save(); }

    void addItem(String type, String color) {
        add(type);
        try { current().put("color", color); } catch (Exception ignored) { }
        commit();
    }

    private void saveToast() { if (save()) toast("Saved"); }

    private void play() { if (save()) toast(AalamEngine.run(this, root)); }

    private void toggle(View v) { v.setVisibility(v.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE); }

    private void selectTool(int t) {
        tool = t;
        if (chrome != null) chrome.invalidate();
    }

    private void export() {
        if (!save()) return;
        try {
            File dir = new File(getExternalFilesDir(null), "asc");
            dir.mkdirs();
            File out = new File(dir, "scene-export.json");
            try (OutputStream os = new FileOutputStream(out)) {
                os.write(scene.toString(2).getBytes("UTF-8"));
            }
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
            i.setType("application/json");
            i.putExtra(android.content.Intent.EXTRA_STREAM, androidx.core.content.FileProvider
                    .getUriForFile(this, getPackageName() + ".fileprovider", out));
            i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(android.content.Intent.createChooser(i, "Scene export"));
        } catch (Exception e) {
            toast("Export fail: " + e.getMessage());
        }
    }

    /** Har badlav se pehle bulao. */
    void remember() {
        undo.push(scene.toString());
        if (undo.size() > 50) undo.removeLast();
        redo.clear();
    }

    private void history(java.util.ArrayDeque<String> from, java.util.ArrayDeque<String> to) {
        if (from.isEmpty()) return;
        try {
            to.push(scene.toString());
            scene = new JSONObject(from.pop());
            objects = scene.getJSONArray("objects");
            selected = -1;
            refresh();
        } catch (Exception ignored) { }
    }

    private void duplicate() {
        if (selected < 0) return;
        try {
            remember();
            JSONObject copy = new JSONObject(objects.getJSONObject(selected).toString());
            set(copy, "position", 0, get(copy, "position", 0) + 1);
            objects.put(copy);
            selected = objects.length() - 1;
            refresh();
        } catch (Exception ignored) { }
    }

    private void delete() {
        if (selected < 0) return;
        remember();
        objects.remove(selected);
        selected = -1;
        refresh();
    }

    /** Game ka GDScript likhne ka box. Ye scene.json ke saath engine tak jata hai. */
    private void editScript() {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setTypeface(android.graphics.Typeface.MONOSPACE);
        input.setTextSize(12);
        input.setMinLines(8);
        input.setText(scene.optString("script",
                "extends Node\n\nfunc _ready():\n    var t := Label.new()\n    t.text = \"Game shuru!\"\n"
                + "    t.position = Vector2(40, 40)\n    add_child(t)\n\nfunc _process(delta):\n    pass\n"));
        new android.app.AlertDialog.Builder(this)
                .setTitle("game.gd")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    remember();
                    try { scene.put("script", input.getText().toString()); } catch (Exception ignored) { }
                    saveToast();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Download kiya hua model player par ya scene me lagata hai. */
    void useModel(String file, boolean asPlayer) {
        try {
            remember();
            if (asPlayer) {
                JSONObject p = scene.optJSONObject("player");
                if (p == null) p = new JSONObject().put("position",
                        new JSONArray().put(0).put(1).put(3));
                scene.put("player", p.put("model", file));
            } else {
                objects.put(new JSONObject().put("type", "model").put("file", file)
                        .put("position", new JSONArray().put(0).put(0).put(0))
                        .put("size", new JSONArray().put(1).put(1).put(1)));
                selected = objects.length() - 1;
            }
            refresh();
            save();
        } catch (Exception e) {
            toast("Model nahi laga: " + e.getMessage());
        }
    }

    void togglePhysics() {
        if (selected < 0) return;
        JSONObject o = objects.optJSONObject(selected);
        put(o, "physics", "dynamic".equals(o.optString("physics")) ? "static" : "dynamic");
    }

    /** Light, camera, effect, AI aur UI ki settings scene.json me likhta hai. */
    private void systems() {
        choose(new String[]{"Light", "Camera", "Effect (chuna hua object)", "Dushman AI (chuna hua object)", "Screen UI"},
                new Runnable[]{
                        () -> pick(scene, "light", "day", "evening", "night"),
                        () -> pick(scene, "camera", "follow", "far", "top"),
                        () -> pickObject("effect", "none", "fire", "smoke", "rain", "explosion"),
                        () -> pickObject("ai", "none", "follow_player"),
                        () -> pick(scene, "ui", "none", "health", "score", "health_score")});
    }

    private void pickObject(String key, String... values) {
        if (current() == null) toast("Pehle object chuno");
        else pick(current(), key, values);
    }

    private void pick(JSONObject target, String key, String... values) {
        Runnable[] actions = new Runnable[values.length];
        for (int i = 0; i < values.length; i++) {
            final String value = values[i];
            actions[i] = () -> {
                put(target, key, value);
                if (save()) toast(key + ": " + value);
            };
        }
        choose(values, actions);
    }

    /** Status bar aur navigation buttons chhupao (swipe se thodi der ke liye dikhte hain). */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) return;
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (objects != null) save();
    }

    private boolean load() {
        try {
            File f = new File(root, "scene.json");
            byte[] data = new byte[(int) f.length()];
            try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
                in.readFully(data);
            }
            scene = new JSONObject(new String(data, "UTF-8"));
            objects = scene.getJSONArray("objects");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean save() {
        try (OutputStream os = new FileOutputStream(new File(root, "scene.json"))) {
            os.write(scene.toString(2).getBytes("UTF-8"));
            return true;
        } catch (Exception e) {
            Toast.makeText(this, "Save fail: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    private void add(String type) {
        try {
            remember();
            JSONObject o = new JSONObject();
            o.put("type", type);
            o.put("position", new JSONArray().put(0).put(0).put(0));
            int s = type.equals("plane") ? 4 : 1;
            o.put("size", new JSONArray().put(s).put(1).put(s));
            o.put("color", COLORS[objects.length() % COLORS.length]);
            objects.put(o);
            selected = objects.length() - 1;
            refresh();
        } catch (Exception ignored) { }
    }

    private double get(JSONObject o, String key, int i) {
        JSONArray a = o.optJSONArray(key);
        double fallback = key.equals("size") ? 1 : 0;
        return a == null ? fallback : a.optDouble(i, fallback);
    }

    private void set(JSONObject o, String key, int i, double value) {
        try {
            JSONArray a = new JSONArray();
            for (int k = 0; k < 3; k++) a.put(k == i ? value : get(o, key, k));
            o.put(key, a);
        } catch (Exception ignored) { }
    }

    private void refresh() {
        list.removeAllViews();
        for (int i = 0; i < objects.length(); i++) {
            final int index = i;
            String name = (i + 1) + ". " + objects.optJSONObject(i).optString("type", "cube");
            Button b = button(name, v -> { selected = index; refresh(); });
            if (i == selected) b.setTextColor(0xFFD4AF37);
            list.addView(b);
        }
        showProps();
        map.invalidate();
        if (bottom != null) bottom.invalidate();
    }

    private void showProps() {
        props.removeAllViews();
        if (selected < 0) {
            props.addView(label("Koi object chuno"));
            return;
        }
        JSONObject o = objects.optJSONObject(selected);
        String[] axis = {"X", "Y (upar)", "Z"};
        for (int i = 0; i < 3; i++) stepper(o, "position", i, "Jagah " + axis[i]);
        for (int i = 0; i < 3; i++) stepper(o, "rotation", i, "Ghumav " + axis[i]);
        for (int i = 0; i < 3; i++) stepper(o, "size", i, "Size " + axis[i]);

        LinearLayout row = new LinearLayout(this);
        for (String c : COLORS) {
            View swatch = new View(this);
            swatch.setBackgroundColor(Color.parseColor(c));
            swatch.setOnClickListener(v -> put(o, "color", c));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(30), 1f);
            p.setMargins(dp(2), dp(6), dp(2), dp(6));
            row.addView(swatch, p);
        }
        props.addView(row);

        boolean dynamic = "dynamic".equals(o.optString("physics"));
        props.addView(button(dynamic ? "Physics: girega" : "Physics: ruka hua",
                v -> put(o, "physics", dynamic ? "static" : "dynamic")));
        props.addView(button("Delete", v -> delete()));
    }

    private void put(JSONObject o, String key, String value) {
        remember();
        try { o.put(key, value); } catch (Exception ignored) { }
        refresh();
    }

    private void stepper(JSONObject o, String key, int i, String title) {
        props.addView(label(title + ": " + get(o, key, i)));
        LinearLayout row = new LinearLayout(this);
        double amount = key.equals("rotation") ? 15 : 0.5;
        for (double step : new double[]{-amount, amount}) {
            row.addView(button(step < 0 ? "\u2212" : "+", v -> {
                remember();
                double value = get(o, key, i) + step;
                set(o, key, i, key.equals("size") ? Math.max(0.5, value) : value);
                refresh();
            }), new LinearLayout.LayoutParams(0, dp(36), 1f));
        }
        props.addView(row);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private ScrollView scroll(View child) {
        ScrollView s = new ScrollView(this);
        s.addView(child);
        return s;
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFFCCCCCC);
        t.setTextSize(11);
        return t;
    }

    private Button button(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(11);
        b.setTextColor(0xFFFFFFFF);
        b.setBackgroundResource(R.drawable.bg_type_card);
        b.setOnClickListener(click);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void choose(String[] items, Runnable[] actions) {
        new android.app.AlertDialog.Builder(this)
                .setItems(items, (d, i) -> actions[i].run()).show();
    }

    /** Upar ka poora hissa: menu bar, toolbar, Hierarchy search, Scene/Game, Inspector. */
    private class Chrome extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final java.util.List<android.graphics.RectF> areas = new java.util.ArrayList<>();
        private final java.util.List<Runnable> taps = new java.util.ArrayList<>();
        private Canvas c;
        private android.graphics.Bitmap logo;

        Chrome(Context context) {
            super(context);
            int id = getResources().getIdentifier("aalam_logo", "drawable", getPackageName());
            if (id != 0) logo = android.graphics.BitmapFactory.decodeResource(getResources(), id);
            p.setFilterBitmap(true);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec);
            setMeasuredDimension(w, Math.round(w * 150 / 1672f));
        }

        private void hit(float x1, float y1, float x2, float y2, Runnable r) {
            areas.add(new android.graphics.RectF(x1, y1, x2, y2));
            taps.add(r);
        }

        private void box(float x1, float y1, float x2, float y2, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            c.drawRoundRect(new android.graphics.RectF(x1, y1, x2, y2), 6, 6, p);
        }

        private void text(String t, float x, float y, float size, int color, boolean bold) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setTextSize(size);
            p.setTypeface(bold ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
            c.drawText(t, x, y, p);
        }

        private void pen(int color, float width) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(width);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(color);
        }

        private void shape(boolean fill, float... v) {
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(v[0], v[1]);
            for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]);
            if (fill) {
                path.close();
                p.setStyle(Paint.Style.FILL);
            }
            c.drawPath(path, p);
        }

        private void cube(float x, float y, float r, int color) {
            pen(color, 2.5f);
            shape(false, x, y - r, x + r, y - r / 2, x + r, y + r / 2, x, y + r, x - r, y + r / 2, x - r, y - r / 2, x, y - r);
            shape(false, x - r, y - r / 2, x, y, x + r, y - r / 2);
            shape(false, x, y, x, y + r);
        }

        private void arc(float x, float y, float r, float start, float sweep) {
            c.drawArc(new android.graphics.RectF(x - r, y - r, x + r, y + r), start, sweep, false, p);
        }

        private void sun(float x, float y, boolean fill, int color) {
            pen(color, 2.5f);
            if (fill) p.setStyle(Paint.Style.FILL_AND_STROKE);
            c.drawCircle(x, y, 6, p);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                c.drawLine(x + (float) Math.cos(a) * 10, y + (float) Math.sin(a) * 10,
                        x + (float) Math.cos(a) * 13, y + (float) Math.sin(a) * 13, p);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            c = canvas;
            areas.clear();
            taps.clear();
            c.save();
            c.scale(getWidth() / 1672f, getWidth() / 1672f);
            int ink = 0xFFE5E7EB, dim = 0xFF8B93A7, panel = 0xFF1B202C;
            box(0, 0, 1672, 150, 0xFF10131C);

            // logo + title
            if (logo != null) c.drawBitmap(logo, null, new android.graphics.RectF(16, 5, 66, 55), p);
            text("Aalam Game Engine", 76, 38, 21, 0xFFFFFFFF, true);

            String[] names = {"File", "Edit", "Assets", "GameObject", "Component", "Window", "Help"};
            float[] at = {295, 374, 453, 544, 681, 806, 908};
            for (int i = 0; i < names.length; i++) {
                text(names[i], at[i], 36, 17, ink, true);
                float x = at[i] + p.measureText(names[i]) + 8;
                pen(ink, 2);
                shape(false, x, 28, x + 4, 33, x + 8, 28);
                final int m = i;
                hit(at[i] - 10, 0, x + 14, 60, () -> open(m));
            }

            box(1168, 8, 1286, 52, 0xFF0B6BFF);
            p.setColor(0xFFFFFFFF);
            shape(true, 1190, 19, 1210, 30, 1190, 41);
            text("Play", 1226, 36, 18, 0xFFFFFFFF, true);
            hit(1168, 0, 1286, 60, SceneEditorActivity.this::play);
            box(1296, 8, 1407, 52, 0xFF2A3040);
            cube(1325, 30, 13, 0xFFFFFFFF);
            text("Build", 1350, 36, 18, 0xFFFFFFFF, true);
            hit(1296, 0, 1407, 60, () -> toast("Build abhi nahi juda"));
            box(1416, 8, 1528, 52, 0xFF6D35E8);
            pen(0xFFFFFFFF, 3);
            shape(false, 1433, 31, 1433, 40, 1453, 40, 1453, 31);
            shape(false, 1443, 33, 1443, 20);
            shape(false, 1437, 25, 1443, 19, 1449, 25);
            text("Export", 1466, 36, 18, 0xFFFFFFFF, true);
            hit(1416, 0, 1528, 60, SceneEditorActivity.this::export);

            // Hierarchy + search
            box(0, 62, 308, 150, panel);
            p.setColor(ink);
            c.drawCircle(26, 76, 4, p);
            pen(ink, 3);
            shape(false, 17, 82, 35, 82);
            shape(false, 26, 82, 26, 88, 20, 96);
            shape(false, 26, 88, 32, 96);
            text("Hierarchy", 47, 90, 17, ink, true);
            box(11, 109, 299, 141, 0xFF0D1018);
            pen(ink, 2.5f);
            c.drawCircle(28, 124, 6, p);
            c.drawLine(33, 129, 37, 133, p);
            text("Search GameObjects...", 54, 131, 16, dim, false);

            // toolbar
            box(316, 62, 1330, 108, panel);
            box(323 + (tool == 0 ? 0 : tool == 1 ? 65 : tool == 2 ? 130 : 193), 65,
                    375 + (tool == 0 ? 0 : tool == 1 ? 65 : tool == 2 ? 130 : 193), 105, 0xFF1565D8);
            pen(0x22FFFFFF, 1);
            for (float x : new float[]{443, 636, 702, 769, 835, 907, 980, 1082}) c.drawLine(x, 66, x, 104, p);
            p.setColor(0xFFFFFFFF);
            shape(true, 341, 72, 357, 87, 349, 87, 354, 96, 349, 98, 345, 89, 341, 94);
            pen(ink, 2.5f);
            shape(false, 399, 85, 425, 85);
            shape(false, 412, 72, 412, 98);
            shape(false, 408, 76, 412, 72, 416, 76);
            shape(false, 408, 94, 412, 98, 416, 94);
            shape(false, 403, 81, 399, 85, 403, 89);
            shape(false, 421, 81, 425, 85, 421, 89);
            arc(476, 85, 10, 20, 310);
            shape(false, 488, 75, 486, 82, 480, 80);
            shape(false, 529, 74, 551, 96);
            shape(false, 551, 74, 529, 96);
            shape(false, 529, 81, 529, 74, 536, 74);
            shape(false, 544, 74, 551, 74, 551, 81);
            shape(false, 551, 89, 551, 96, 544, 96);
            shape(false, 536, 96, 529, 96, 529, 89);
            c.drawRect(591, 74, 613, 96, p);
            p.setColor(0xFFC3C8D4);
            shape(true, 657, 84, 669, 74, 681, 84, 681, 96, 673, 96, 673, 89, 665, 89, 665, 96, 657, 96);
            shape(true, 724, 74, 735, 74, 739, 79, 748, 79, 748, 96, 724, 96);
            box(731, 84, 741, 92, panel);
            sun(802, 85, false, ink);
            sun(869, 85, true, 0xFFC3C8D4);
            cube(942, 85, 13, ink);
            pen(dim, 3);
            shape(false, 1010, 78, 1004, 84, 1010, 90);
            shape(false, 1004, 84, 1018, 84, 1026, 88, 1026, 94);
            pen(dim, 2);
            c.drawLine(1041, 89, 1048, 96, p);
            c.drawLine(1048, 89, 1041, 96, p);
            pen(ink, 3);
            shape(false, 1114, 77, 1108, 83, 1114, 89);
            shape(false, 1108, 83, 1122, 83, 1129, 87, 1129, 95);
            pen(dim, 3);
            shape(false, 1183, 77, 1189, 83, 1183, 89);
            shape(false, 1189, 83, 1175, 83, 1170, 87, 1170, 95);
            float[] starts = {323, 388, 453, 516};
            for (int i = 0; i < 4; i++) {
                final int t = i;
                hit(starts[i], 62, starts[i] + 55, 108, () -> selectTool(t));
            }
            hit(575, 62, 636, 108, () -> map.view(0, 1.4));
            hit(636, 62, 702, 108, () -> map.view(0.6, 0.55));
            hit(702, 62, 769, 108, () -> { map.grid = !map.grid; map.invalidate(); });
            hit(769, 62, 907, 108, () -> { map.shaded = !map.shaded; map.invalidate(); });
            hit(907, 62, 980, 108, () -> add("cube"));
            hit(980, 62, 1060, 108, () -> history(undo, redo));
            hit(1090, 62, 1150, 108, () -> history(undo, redo));
            hit(1150, 62, 1210, 108, () -> history(redo, undo));

            // Scene / Game tabs
            box(316, 112, 1330, 150, panel);
            box(316, 112, 430, 150, 0xFF17457F);
            cube(336, 130, 11, 0xFFFFFFFF);
            text("Scene", 357, 136, 16, 0xFFFFFFFF, true);
            box(453, 123, 475, 138, ink);
            text("Game", 485, 136, 16, ink, true);
            hit(436, 112, 540, 150, SceneEditorActivity.this::play);
            pen(dim, 2.5f);
            c.drawLine(1305, 124, 1317, 136, p);
            c.drawLine(1317, 124, 1305, 136, p);
            hit(1285, 112, 1330, 150, SceneEditorActivity.this::finish);

            // Inspector
            box(1337, 62, 1672, 106, panel);
            box(1337, 108, 1468, 150, 0xFF262C3B);
            cube(1360, 124, 11, 0xFF3B9BFF);
            text("Inspector", 1382, 130, 17, ink, true);
            pen(dim, 2.5f);
            c.drawLine(1644, 118, 1656, 130, p);
            c.drawLine(1656, 118, 1644, 130, p);
            hit(1625, 108, 1672, 150, () -> toggle(rightPane));
            c.restore();
        }

        private void open(int menu) {
            if (menu == 0) choose(new String[]{"Save", "Export", "Close"}, new Runnable[]{
                    SceneEditorActivity.this::saveToast, SceneEditorActivity.this::export, SceneEditorActivity.this::finish});
            else if (menu == 1) choose(new String[]{"Undo", "Redo", "Duplicate", "Delete"}, new Runnable[]{
                    () -> history(undo, redo), () -> history(redo, undo),
                    SceneEditorActivity.this::duplicate, SceneEditorActivity.this::delete});
            else if (menu == 2) AnimationLibrary.show(SceneEditorActivity.this, root, SceneEditorActivity.this::useModel);
            else if (menu == 3) choose(new String[]{"Cube", "Sphere", "Plane"}, new Runnable[]{
                    () -> add("cube"), () -> add("sphere"), () -> add("plane")});
            else if (menu == 4) choose(new String[]{"Physics", "Game script", "Game systems"}, new Runnable[]{
                    SceneEditorActivity.this::togglePhysics, SceneEditorActivity.this::editScript,
                    SceneEditorActivity.this::systems});
            else if (menu == 5) choose(new String[]{"Hierarchy", "Inspector"}, new Runnable[]{
                    () -> toggle(leftPane), () -> toggle(rightPane)});
            else toast("Ghaseeto: camera, do ungli: zoom");
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                float k = 1672f / getWidth(), x = e.getX() * k, y = e.getY() * k;
                for (int i = 0; i < areas.size(); i++) {
                    if (areas.get(i).contains(x, y)) {
                        taps.get(i).run();
                        break;
                    }
                }
            }
            return true;
        }
    }

    /** 3D view: khali jagah ghaseeto to camera ghoome, object ghaseeto to wo khiske. */
    private class MapView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private double yaw = 0.6, pitch = 0.55, startX, startZ;
        private float lastX, lastY, downX, downY;
        private boolean dragging;
        private float zoom = 1f;
        private double startRot, startSize[] = new double[3];
        boolean grid = true, shaded = true;
        private final android.view.ScaleGestureDetector pinch;

        MapView(Context c) {
            super(c);
            pinch = new android.view.ScaleGestureDetector(c, new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override
                public boolean onScale(android.view.ScaleGestureDetector d) {
                    zoom = Math.max(0.3f, Math.min(4f, zoom * d.getScaleFactor()));
                    invalidate();
                    return true;
                }
            });
        }

        void view(double newYaw, double newPitch) {
            yaw = newYaw;
            pitch = newPitch;
            zoom = 1f;
            invalidate();
        }

        private float unit() { return dp(32) * zoom; }

        /** 3D point -> {screenX, screenY, gehrai} */
        private float[] project(double x, double y, double z) {
            double rx = x * Math.cos(yaw) - z * Math.sin(yaw);
            double rz = x * Math.sin(yaw) + z * Math.cos(yaw);
            return new float[]{
                    (float) (getWidth() / 2f + rx * unit()),
                    (float) (getHeight() / 2f + (rz * Math.sin(pitch) - y * Math.cos(pitch)) * unit()),
                    (float) (rz * Math.cos(pitch) + y * Math.sin(pitch))};
        }

        private float depth(int i) {
            JSONObject o = objects.optJSONObject(i);
            if ("plane".equals(o.optString("type"))) return -1000;
            return project(get(o, "position", 0), get(o, "position", 1), get(o, "position", 2))[2];
        }

        private int colorOf(JSONObject o, float shade) {
            int c;
            try {
                c = Color.parseColor(o.optString("color", COLORS[0]));
            } catch (IllegalArgumentException e) {
                c = Color.GRAY;
            }
            return Color.rgb((int) (Color.red(c) * shade), (int) (Color.green(c) * shade), (int) (Color.blue(c) * shade));
        }

        private void line(Canvas c, int color, double x1, double y1, double z1, double x2, double y2, double z2) {
            float[] a = project(x1, y1, z1), b = project(x2, y2, z2);
            paint.setColor(color);
            paint.setStrokeWidth(dp(1));
            c.drawLine(a[0], a[1], b[0], b[1], paint);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.clipRect(0, 0, getWidth(), getHeight());
            c.drawColor(0xFF2B3040);
            for (int i = -10; grid && i <= 10; i++) {
                line(c, 0x30FFFFFF, i, -0.5, -10, i, -0.5, 10);
                line(c, 0x30FFFFFF, -10, -0.5, i, 10, -0.5, i);
            }
            java.util.List<Integer> order = new java.util.ArrayList<>();
            for (int i = 0; i < objects.length(); i++) order.add(i);
            java.util.Collections.sort(order, (a, b) -> Float.compare(depth(a), depth(b)));
            for (int i : order) drawObject(c, i);
            if (selected >= 0) {
                JSONObject o = objects.optJSONObject(selected);
                double x = get(o, "position", 0), y = get(o, "position", 1), z = get(o, "position", 2);
                line(c, Color.RED, x, y, z, x + 2, y, z);
                line(c, Color.GREEN, x, y, z, x, y + 2, z);
                line(c, Color.BLUE, x, y, z, x, y, z + 2);
            }
        }

        private void drawObject(Canvas c, int index) {
            JSONObject o = objects.optJSONObject(index);
            double x = get(o, "position", 0), y = get(o, "position", 1), z = get(o, "position", 2);
            double w = get(o, "size", 0) / 2, h = get(o, "size", 1) / 2, d = get(o, "size", 2) / 2;
            String type = o.optString("type");
            if (type.equals("sphere")) {
                float[] p = project(x, y, z);
                paint.setColor(colorOf(o, 1f));
                c.drawCircle(p[0], p[1], (float) w * unit(), paint);
                return;
            }
            if (type.equals("plane")) h = 0;
            float[][] v = new float[8][];
            for (int i = 0; i < 8; i++) {
                double[] p = {(i & 1) == 0 ? -w : w, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -d : d};
                for (int axis = 0; axis < 3; axis++) { // X, phir Y, phir Z
                    double a = Math.toRadians(o.optJSONArray("rotation") == null ? 0 : get(o, "rotation", axis));
                    int m = (axis + 1) % 3, n = (axis + 2) % 3;
                    double pm = p[m] * Math.cos(a) - p[n] * Math.sin(a);
                    p[n] = p[m] * Math.sin(a) + p[n] * Math.cos(a);
                    p[m] = pm;
                }
                v[i] = project(x + p[0], y + p[1], z + p[2]);
            }
            int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 5, 7, 3}, {2, 3, 7, 6}, {0, 1, 5, 4}};
            float[] shade = {0.7f, 0.85f, 0.6f, 0.75f, 1f, 0.5f};
            Integer[] order = {0, 1, 2, 3, 4, 5};
            java.util.Arrays.sort(order, (a, b) -> {
                float da = 0, db = 0;
                for (int k = 0; k < 4; k++) {
                    da += v[faces[a][k]][2];
                    db += v[faces[b][k]][2];
                }
                return Float.compare(da, db);
            });
            for (int f : order) {
                android.graphics.Path path = new android.graphics.Path();
                path.moveTo(v[faces[f][0]][0], v[faces[f][0]][1]);
                for (int k = 1; k < 4; k++) path.lineTo(v[faces[f][k]][0], v[faces[f][k]][1]);
                path.close();
                paint.setColor(colorOf(o, shaded ? shade[f] : 1f));
                c.drawPath(path, paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            pinch.onTouchEvent(e);
            if (e.getPointerCount() > 1) {
                dragging = false;
                lastX = -1;
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                downX = lastX = e.getX();
                downY = lastY = e.getY();
                dragging = false;
                float best = -Float.MAX_VALUE;
                for (int i = 0; i < objects.length(); i++) {
                    JSONObject o = objects.optJSONObject(i);
                    float[] p = project(get(o, "position", 0), get(o, "position", 1), get(o, "position", 2));
                    double reach = Math.max(0.6, get(o, "size", 0) / 2) * unit();
                    if (Math.hypot(e.getX() - p[0], e.getY() - p[1]) <= reach && depth(i) > best) {
                        best = depth(i);
                        selected = i;
                        dragging = true;
                        startX = get(o, "position", 0);
                        startZ = get(o, "position", 2);
                        startRot = o.optJSONArray("rotation") == null ? 0 : get(o, "rotation", 1);
                        for (int k = 0; k < 3; k++) startSize[k] = get(o, "size", k);
                    }
                }
                if (dragging) {
                    if (tool != 0) remember();
                    refresh();
                }
                if (tool == 0) dragging = false;
            } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                if (dragging) {
                    JSONObject o = objects.optJSONObject(selected);
                    if (tool == 1) {
                        double a = (e.getX() - downX) / unit();
                        double b = (e.getY() - downY) / (unit() * Math.sin(pitch));
                        set(o, "position", 0, Math.round((startX + a * Math.cos(yaw) + b * Math.sin(yaw)) * 2) / 2.0);
                        set(o, "position", 2, Math.round((startZ - a * Math.sin(yaw) + b * Math.cos(yaw)) * 2) / 2.0);
                    } else if (tool == 2) {
                        set(o, "rotation", 1, Math.round((startRot + (e.getX() - downX) / dp(2)) / 5) * 5);
                    } else {
                        double factor = Math.max(0.1, 1 + (e.getX() - downX) / dp(150));
                        for (int k = 0; k < 3; k++) set(o, "size", k, Math.max(0.5, Math.round(startSize[k] * factor * 2) / 2.0));
                    }
                } else if (lastX >= 0) {
                    yaw += (e.getX() - lastX) * 0.008;
                    pitch = Math.max(0.2, Math.min(1.4, pitch + (e.getY() - lastY) * 0.008));
                }
                lastX = e.getX();
                lastY = e.getY();
                invalidate();
            } else if (e.getAction() == MotionEvent.ACTION_UP && dragging) {
                showProps();
            }
            return true;
        }
    }
}
