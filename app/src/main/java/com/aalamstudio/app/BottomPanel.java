package com.aalamstudio.app;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Editor ka neeche wala hissa. Naap (1672 x 298). */
public class BottomPanel extends View {
    private static final int BG = 0xFF10131C, PANEL = 0xFF1B202C, FIELD = 0xFF0D1018, TILE = 0xFF2A3040,
            INK = 0xFFE5E7EB, DIM = 0xFF8B93A7, BLUE = 0xFF2F9BFF, PURPLE = 0xFF9B4DFF, GREEN = 0xFF7CFC54;
    private static final String[] TIMES = {"0", "0.5", "1", "1.5", "2"};
    private static final float[] KEY_X = {877, 959, 1061, 1194, 1291};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SceneEditorActivity act;
    private final List<RectF> areas = new ArrayList<>();
    private final List<Runnable> taps = new ArrayList<>();
    private final List<String> logs = new ArrayList<>();
    private Canvas c;
    private boolean console, showTimeline = true, showSettings = true, playing;
    private int cursor;

    public BottomPanel(Context context) {
        super(context);
        act = (SceneEditorActivity) context;
    }

    public void log(String text) {
        logs.add(text);
        if (logs.size() > 9) logs.remove(0);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Math.round(w * 298 / 1672f));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float k = 1672f / getWidth(), x = e.getX() * k, y = e.getY() * k;
            for (int i = areas.size() - 1; i >= 0; i--) {
                if (areas.get(i).contains(x, y)) {
                    taps.get(i).run();
                    invalidate();
                    break;
                }
            }
        }
        return true;
    }

    private void hit(float x1, float y1, float x2, float y2, Runnable r) {
        areas.add(new RectF(x1, y1, x2, y2));
        taps.add(r);
    }

    // ---------- Assets ----------

    private void asset(int i) {
        String[] type = {"", "cube", "sphere", "cube", "", "sphere", "sphere", "cube", "sphere", "cube"};
        String[] color = {"", "#22C55E", "#9AA0A6", "#8D5A2B", "", "#FFCC33", "#EF4444", "#3B82F6", "#FF7A00", "#D32F2F"};
        String[] file = {"player.glb", "tree.glb", "rock.glb", "house.glb", "", "", "", "", "", "enemy.glb"};
        if (i == 4) { act.toast("Skybox abhi nahi juda"); return; }
        boolean have = !file[i].isEmpty() && new File(new File(act.root(), "models"), file[i]).isFile();
        if (i == 0) act.useModel(have ? file[i] : "", true);
        else if (have) act.useModel(file[i], false);
        else act.addItem(type[i], color[i]);
        act.toast(have || i == 0 ? "Scene me juda" : "Model nahi hai, simple shape juda");
    }

    private void openFolder(String name) {
        File dir = new File(act.root(), name.toLowerCase(java.util.Locale.ROOT));
        String[] files = dir.list();
        if (files == null || files.length == 0) { act.toast(name + " folder khali hai"); return; }
        new AlertDialog.Builder(act).setTitle(name).setItems(files, (d, i) -> {
            if (files[i].endsWith(".glb") && name.equals("Models")) act.useModel(files[i], false);
            else act.toast(files[i]);
        }).show();
    }

    // ---------- Rigidbody aur Settings ----------

    private JSONObject settingsJson() {
        JSONObject s = act.scene().optJSONObject("settings");
        if (s == null) {
            s = new JSONObject();
            try { act.scene().put("settings", s); } catch (Exception ignored) { }
        }
        return s;
    }

    private void number(String title, String key, double fallback) {
        JSONObject o = act.current();
        if (o == null) { act.toast("Pehle object chuno"); return; }
        EditText input = new EditText(act);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setText(String.valueOf(o.optDouble(key, fallback)));
        new AlertDialog.Builder(act).setTitle(title).setView(input)
                .setPositiveButton("OK", (d, w) -> {
                    try {
                        double v = Double.parseDouble(input.getText().toString());
                        if (key.equals("mass")) v = Math.max(0.01, v);
                        act.remember();
                        o.put(key, v);
                        o.put("physics", "dynamic");
                        act.commit();
                    } catch (Exception e) {
                        act.toast("Sahi number likho");
                    }
                }).show();
    }

    private void pick(String key, String[] items) {
        new AlertDialog.Builder(act).setItems(items, (d, i) -> {
            try {
                act.remember();
                settingsJson().put(key, items[i]);
                act.commit();
            } catch (Exception ignored) { }
        }).show();
    }

    // ---------- Timeline ----------

    private JSONObject keys() {
        JSONObject o = act.current();
        return o == null ? null : o.optJSONObject("keys");
    }

    private JSONArray copy(JSONObject o, String name, double fallback) {
        JSONArray out = new JSONArray(), in = o.optJSONArray(name);
        for (int i = 0; i < 3; i++) {
            try { out.put(in == null ? fallback : in.optDouble(i, fallback)); } catch (Exception ignored) { }
        }
        return out;
    }

    private void record() {
        JSONObject o = act.current();
        if (o == null) { act.toast("Pehle object chuno"); return; }
        try {
            act.remember();
            JSONObject k = o.optJSONObject("keys");
            if (k == null) o.put("keys", k = new JSONObject());
            k.put(TIMES[cursor], new JSONObject()
                    .put("position", copy(o, "position", 0))
                    .put("rotation", copy(o, "rotation", 0))
                    .put("size", copy(o, "size", 1)));
            act.commit();
            act.toast("Keyframe " + TIMES[cursor] + "s save hua");
        } catch (Exception e) {
            act.toast("Keyframe fail");
        }
    }

    private void removeKey() {
        JSONObject k = keys();
        if (k == null || !k.has(TIMES[cursor])) return;
        act.remember();
        k.remove(TIMES[cursor]);
        act.commit();
    }

    private void seek(int i) {
        cursor = Math.max(0, Math.min(4, i));
        JSONObject k = keys();
        JSONObject pose = k == null ? null : k.optJSONObject(TIMES[cursor]);
        if (pose != null) {
            try {
                for (String n : new String[]{"position", "rotation", "size"}) {
                    act.current().put(n, copy(pose, n, 0));
                }
                act.commit();
            } catch (Exception ignored) { }
        }
        invalidate();
    }

    private void preview() {
        if (playing) { playing = false; return; }
        if (keys() == null) { act.toast("Pehle keyframe record karo"); return; }
        playing = true;
        step(0);
    }

    private void step(int i) {
        if (!playing) return;
        if (i > 4) {
            playing = false;
            seek(0);
            return;
        }
        seek(i);
        postDelayed(() -> step(i + 1), 500);
    }

    @Override
    protected void onDetachedFromWindow() {
        playing = false;
        super.onDetachedFromWindow();
    }

    // ---------- Drawing ----------

    private void box(float x1, float y1, float x2, float y2, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRoundRect(new RectF(x1, y1, x2, y2), 6, 6, p);
    }

    private void circle(float x, float y, float r, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawCircle(x, y, r, p);
    }

    private void poly(int color, float... v) {
        Path path = new Path();
        path.moveTo(v[0], v[1]);
        for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]);
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(path, p);
    }

    private void line(float x1, float y1, float x2, float y2, int color, float width) {
        p.setColor(color);
        p.setStrokeWidth(width);
        c.drawLine(x1, y1, x2, y2, p);
    }

    private void text(String t, float x, float y, float size, int color, boolean bold) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextSize(size);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        c.drawText(t, x, y, p);
    }

    private void cross(float x, float y) {
        line(x - 6, y - 6, x + 6, y + 6, INK, 2.5f);
        line(x + 6, y - 6, x - 6, y + 6, INK, 2.5f);
    }

    private void diamond(float x, float y, float r, int color) {
        poly(color, x, y - r, x + r, y, x, y + r, x - r, y);
    }

    private void folder(float x, float y, int color) {
        box(x, y, x + 9, y + 6, color);
        box(x, y + 3, x + 21, y + 16, color);
    }

    private void field(float y, String label, String value) {
        text(label, 1360, y + 6, 16, INK, false);
        box(1495, y - 12, 1649, y + 12, FIELD);
        text(value, 1501, y + 6, 16, INK, false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        c = canvas;
        areas.clear();
        taps.clear();
        c.save();
        c.scale(getWidth() / 1672f, getWidth() / 1672f);
        box(0, 0, 1672, 298, BG);
        project();
        if (showTimeline) timeline();
        settings();
        c.restore();
    }

    private void project() {
        box(8, 8, 711, 294, PANEL);
        box(console ? 150 : 8, 8, console ? 275 : 133, 43, 0xFF17457F);
        folder(19, 18, INK);
        text("Project", 50, 32, 17, INK, true);
        text("Console", 184, 32, 17, INK, true);
        text("Animation", 313, 32, 17, INK, true);
        text("Timeline", 457, 32, 17, INK, true);
        hit(8, 0, 140, 48, () -> console = false);
        hit(150, 0, 275, 48, () -> console = true);
        hit(285, 0, 420, 48, () -> AnimationLibrary.show(act, act.root(), act::useModel));
        hit(428, 0, 560, 48, () -> showTimeline = true);

        if (console) {
            for (int i = 0; i < logs.size(); i++) text(logs.get(i), 24, 72 + i * 24, 16, INK, false);
            text("Saaf karo", 620, 32, 16, DIM, false);
            hit(610, 0, 700, 48, logs::clear);
            return;
        }

        folder(18, 59, DIM);
        text("Assets", 47, 72, 16, INK, false);
        String[] folders = {"Models", "Materials", "Textures", "Prefabs", "Scenes", "Scripts", "Sounds"};
        for (int i = 0; i < folders.length; i++) {
            float y = 97 + i * 26.2f;
            folder(39, y - 8, 0xFFF5B325);
            text(folders[i], 67, y + 5, 16, INK, false);
            final String name = folders[i];
            hit(30, y - 13, 180, y + 13, () -> openFolder(name));
        }

        String[] names = {"Player", "Tree", "Rock", "House", "Skybox",
                "Coin", "Health", "Button", "Explosion", "Enemy"};
        int[] colors = {0xFFC62828, 0xFF43A047, 0xFF9AA0A6, 0xFF8D5A2B, 0xFF4FA8F0,
                0xFFFFCC33, 0xFFE53935, 0xFF1E88E5, 0xFFFF7A00, 0xFFD32F2F};
        float[] left = {195, 298, 400, 502, 603};
        for (int i = 0; i < names.length; i++) {
            float x = left[i % 5], y = i < 5 ? 64 : 173;
            box(x, y, x + 89, y + 79, TILE);
            circle(x + 44, y + 40, 24, colors[i]);
            p.setTextSize(15);
            p.setTypeface(Typeface.DEFAULT);
            text(names[i], x + 44 - p.measureText(names[i]) / 2, y + 96, 15, INK, false);
            final int index = i;
            hit(x, y, x + 89, y + 100, () -> asset(index));
        }
    }

    private void timeline() {
        box(718, 8, 1328, 294, PANEL);
        JSONObject o = act.current();
        text(o == null ? "Object chuno" : "Animation: " + o.optString("type"), 735, 32, 17, INK, true);
        cross(1310, 27);
        hit(1285, 8, 1328, 48, () -> showTimeline = false);

        line(730, 57, 730, 74, INK, 3);
        poly(INK, 748, 57, 734, 65, 748, 74);
        poly(INK, 787, 57, 771, 65, 787, 74);
        poly(playing ? BLUE : INK, 811, 57, 828, 65, 811, 74);
        poly(INK, 851, 57, 865, 65, 851, 74);
        line(868, 57, 868, 74, INK, 3);
        line(904, 58, 904, 73, DIM, 3);
        line(918, 58, 918, 73, DIM, 3);
        circle(968, 65, 9, 0xFFEF4444);
        line(996, 65, 1018, 65, INK, 3);
        hit(722, 50, 755, 82, () -> seek(0));
        hit(760, 50, 798, 82, () -> seek(cursor - 1));
        hit(800, 50, 840, 82, this::preview);
        hit(844, 50, 875, 82, () -> seek(4));
        hit(890, 50, 935, 82, () -> playing = false);
        hit(950, 50, 986, 82, this::record);
        hit(990, 50, 1026, 82, this::removeKey);
        box(1227, 53, 1320, 77, FIELD);
        text(TIMES[cursor] + "s / 2s", 1245, 71, 15, INK, true);

        line(720, 88, 1326, 88, TILE, 1.5f);
        for (int i = 0; i < 5; i++) {
            text(TIMES[i] + "s", KEY_X[i] - 10, 111, 15, INK, false);
            line(KEY_X[i], 120, KEY_X[i], 290, TILE, 1.5f);
            final int index = i;
            hit(KEY_X[i] - 35, 90, KEY_X[i] + 35, 290, () -> seek(index));
        }
        String[] tracks = {"Position", "Rotation", "Scale"};
        int[] colors = {BLUE, PURPLE, GREEN};
        JSONObject k = keys();
        for (int i = 0; i < 3; i++) {
            float y = 150 + i * 36.5f;
            box(732, y - 6, 743, y + 6, colors[i]);
            text(tracks[i], 750, y + 5, 16, INK, false);
            for (int j = 0; k != null && j < 5; j++) {
                if (k.has(TIMES[j])) diamond(KEY_X[j], y, 8, colors[i]);
            }
        }
        line(KEY_X[cursor], 118, KEY_X[cursor], 286, BLUE, 3);
    }

    private void settings() {
        JSONObject o = act.current();
        box(1337, 0, 1668, 127, PANEL);
        boolean dynamic = o != null && "dynamic".equals(o.optString("physics"));
        text(dynamic ? "Rigidbody: ON" : "Rigidbody: OFF", 1360, 28, 17, INK, true);
        hit(1337, 0, 1668, 40, () -> act.togglePhysics());
        field(54, "Mass", o == null ? "-" : String.valueOf(o.optDouble("mass", 1)));
        field(82, "Drag", o == null ? "-" : String.valueOf(o.optDouble("drag", 0)));
        field(110, "Angular Drag", o == null ? "-" : String.valueOf(o.optDouble("angular_drag", 0.05)));
        hit(1337, 42, 1668, 67, () -> number("Mass", "mass", 1));
        hit(1337, 69, 1668, 95, () -> number("Drag", "drag", 0));
        hit(1337, 97, 1668, 125, () -> number("Angular Drag", "angular_drag", 0.05));

        box(1337, 133, 1668, 294, PANEL);
        text("Project Settings", 1360, 157, 17, INK, true);
        if (!showSettings) {
            text("Kholne ke liye dabao", 1360, 200, 16, DIM, false);
            hit(1337, 133, 1668, 294, () -> showSettings = true);
            return;
        }
        cross(1645, 151);
        hit(1620, 133, 1668, 172, () -> showSettings = false);
        JSONObject s = settingsJson();
        field(187, "Resolution", s.optString("resolution", "1280x720"));
        field(216, "FPS", s.optString("fps", "60"));
        field(245, "Quality", s.optString("quality", "High"));
        hit(1337, 175, 1668, 200, () -> pick("resolution", new String[]{"1280x720", "1920x1080"}));
        hit(1337, 203, 1668, 229, () -> pick("fps", new String[]{"30", "60", "120"}));
        hit(1337, 232, 1668, 258, () -> pick("quality", new String[]{"Low", "High"}));
        boolean vsync = s.optBoolean("vsync", true);
        box(1361, 264, 1380, 283, vsync ? BLUE : FIELD);
        text(vsync ? "VSync ON" : "VSync OFF", 1388, 279, 16, INK, false);
        hit(1337, 262, 1668, 292, () -> {
            try {
                act.remember();
                s.put("vsync", !vsync);
                act.commit();
            } catch (Exception ignored) { }
        });
    }
}
