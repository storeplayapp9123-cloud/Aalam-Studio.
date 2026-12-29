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
    private final Button[] toolButtons = new Button[4];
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

        LinearLayout top = bar(0xFF12151F);
        TextView title = label("  \u25B2 3D Game Editor   ");
        title.setTextSize(14);
        title.setTextColor(0xFFFFFFFF);
        top.addView(title);
        menu(top, "File", new String[]{"Save", "Export", "Close"},
                new Runnable[]{this::saveToast, this::export, this::finish});
        menu(top, "Edit", new String[]{"Undo", "Redo", "Duplicate", "Delete"},
                new Runnable[]{() -> history(undo, redo), () -> history(redo, undo), this::duplicate, this::delete});
        menu(top, "Assets", new String[]{"Models (bhaag 4 me)"}, new Runnable[]{() -> toast("Assets panel baad ke bhaag me")});
        menu(top, "GameObject", new String[]{"Cube", "Sphere", "Plane"},
                new Runnable[]{() -> add("cube"), () -> add("sphere"), () -> add("plane")});
        menu(top, "Component", new String[]{"Physics on/off"}, new Runnable[]{this::togglePhysics});
        menu(top, "Window", new String[]{"Hierarchy", "Inspector"},
                new Runnable[]{() -> toggle(leftPane), () -> toggle(rightPane)});
        menu(top, "Help", new String[]{"Kaise chalayein"}, new Runnable[]{() ->
                toast("Khali jagah ghaseeto: camera. Do ungli: zoom. Tool chun kar object ghaseeto.")});
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(colored("\u25B6 Play", 0xFF1677FF, this::play));
        top.addView(colored("\u25A3 Build", 0xFF2A3042, () -> toast("Compiler me 3D game build abhi nahi juda")));
        top.addView(colored("\u2912 Export", 0xFF7C3AED, this::export));
        top.addView(colored("\u2715", 0xFF12151F, this::finish));

        LinearLayout tools = bar(0xFF1B2030);
        String[] icons = {"\u2196", "\u2725", "\u27F3", "\u2922"};
        for (int i = 0; i < 4; i++) {
            final int t = i;
            toolButtons[i] = colored(icons[i], 0xFF1B2030, () -> selectTool(t));
            tools.addView(toolButtons[i]);
        }
        tools.addView(colored("\u25A2 Top", 0xFF1B2030, () -> map.view(0, 1.4)));
        tools.addView(colored("\u2302 Reset", 0xFF1B2030, () -> map.view(0.6, 0.55)));
        tools.addView(colored("\u25A6 Grid", 0xFF1B2030, () -> { map.grid = !map.grid; map.invalidate(); }));
        tools.addView(colored("\u2600 Shade", 0xFF1B2030, () -> { map.shaded = !map.shaded; map.invalidate(); }));
        tools.addView(colored("\u2752 Cube", 0xFF1B2030, () -> add("cube")));
        tools.addView(colored("\u21B6", 0xFF1B2030, () -> history(undo, redo)));
        tools.addView(colored("\u21B7", 0xFF1B2030, () -> history(redo, undo)));

        LinearLayout tabs = bar(0xFF12151F);
        tabs.addView(colored("\u25A3 Scene", 0xFF1B4F9C, () -> map.invalidate()));
        tabs.addView(colored("\u25B6 Game", 0xFF12151F, this::play));

        LinearLayout left = column();
        left.addView(label("  Hierarchy"));
        list = column();
        left.addView(list);

        map = new MapView(this);
        props = column();

        LinearLayout assets = new LinearLayout(this);
        assets.setBackgroundColor(0xFF1B2030);
        assets.addView(button("\u25A0 Cube", v -> add("cube")));
        assets.addView(button("\u25CF Sphere", v -> add("sphere")));
        assets.addView(button("\u25B1 Plane", v -> add("plane")));

        LinearLayout center = column();
        center.addView(tools, new LinearLayout.LayoutParams(-1, dp(40)));
        center.addView(tabs, new LinearLayout.LayoutParams(-1, dp(34)));
        center.addView(map, new LinearLayout.LayoutParams(-1, 0, 1f));
        center.addView(assets, new LinearLayout.LayoutParams(-1, dp(56)));

        LinearLayout body = new LinearLayout(this);
        body.addView(leftPane = scroll(left), new LinearLayout.LayoutParams(dp(160), -1));
        body.addView(center, new LinearLayout.LayoutParams(0, -1, 1f));
        body.addView(rightPane = scroll(props), new LinearLayout.LayoutParams(dp(220), -1));

        page.addView(top, new LinearLayout.LayoutParams(-1, dp(46)));
        page.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(page);
        selectTool(0);
        refresh();
    }

    private LinearLayout bar(int color) {
        LinearLayout l = new LinearLayout(this);
        l.setBackgroundColor(color);
        l.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return l;
    }

    private Button colored(String text, int color, Runnable action) {
        Button b = button(text, v -> action.run());
        b.setBackgroundColor(color);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(11), 0, dp(11), 0);
        return b;
    }

    private void menu(LinearLayout bar, String name, String[] items, Runnable[] actions) {
        Button b = colored(name + " \u25BE", 0xFF12151F, () -> { });
        b.setOnClickListener(v -> {
            android.widget.PopupMenu m = new android.widget.PopupMenu(this, v);
            for (int i = 0; i < items.length; i++) m.getMenu().add(0, i, i, items[i]);
            m.setOnMenuItemClickListener(item -> { actions[item.getItemId()].run(); return true; });
            m.show();
        });
        bar.addView(b);
    }

    private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show(); }

    private void saveToast() { if (save()) toast("Saved"); }

    private void play() { if (save()) toast(AalamEngine.run(this, root)); }

    private void toggle(View v) { v.setVisibility(v.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE); }

    private void selectTool(int t) {
        tool = t;
        for (int i = 0; i < 4; i++) toolButtons[i].setBackgroundColor(i == t ? 0xFF1677FF : 0xFF1B2030);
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
    private void remember() {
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

    private void togglePhysics() {
        if (selected < 0) return;
        JSONObject o = objects.optJSONObject(selected);
        put(o, "physics", "dynamic".equals(o.optString("physics")) ? "static" : "dynamic");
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
