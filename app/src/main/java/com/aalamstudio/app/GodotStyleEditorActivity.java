package com.aalamstudio.app;

import android.app.Activity;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.graphics.*;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;

public class GodotStyleEditorActivity extends Activity {
    static final int BG = 0xFF1D2229, PANEL = 0xFF262C36, FIELD = 0xFF1A1E25,
            BLUE = 0xFF478CBF, TEXT = 0xFFE0E0E0, DIM = 0xFF666C75;

    static class Node {
        String name; float x, y, z, size = 1; boolean visible = true;
        Node(String n) { name = n; }
        Node copy() {
            Node c = new Node(name);
            c.x = x; c.y = y; c.z = z; c.size = size; c.visible = visible;
            return c;
        }
    }

    ArrayList<Node> nodes = new ArrayList<>();
    ArrayList<ArrayList<Node>> undo = new ArrayList<>(), redo = new ArrayList<>();
    int selected = -1, count = 0;
    String tool = "Select";
    LinearLayout tree, inspector, toolbar;
    TextView output;
    Viewport view;
    float unit;

    int d(float v) { return Math.round(v * unit); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        unit = Math.max(w, h) / 1280f;

        LinearLayout root = box(true);
        root.setBackgroundColor(BG);

        LinearLayout top = box(false);
        for (String s : new String[]{"Scene", "Project", "Debug", "Editor", "Help"}) off(top, s);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        off(top, "2D");
        label(top, "3D", BLUE);
        off(top, "Script");
        off(top, "Game");
        off(top, "AssetLib");
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        off(top, "▶");
        off(top, "❚❚");
        off(top, "■");
        root.addView(top, -1, d(40));

        LinearLayout mid = box(false);

        LinearLayout left = box(true);
        left.setBackgroundColor(PANEL);
        LinearLayout sceneBar = box(false);
        label(sceneBar, "Scene", BLUE);
        button(sceneBar, "+ Add", () -> add(null));
        button(sceneBar, "Copy", () -> { if (selected >= 0) add(nodes.get(selected)); });
        button(sceneBar, "Delete", () -> {
            if (selected < 0) return;
            save();
            log("Deleted " + nodes.remove(selected).name);
            selected = -1;
            refresh();
        });
        left.addView(sceneBar, -1, d(36));
        tree = box(true);
        left.addView(scroll(tree), new LinearLayout.LayoutParams(-1, 0, 1));
        label(left, "FileSystem", BLUE);
        for (String s : new String[]{"★ Favorites", "▸ res://", "   ▸ level", "   ▸ player", "   ▸ models"})
            label(left, s, DIM);
        mid.addView(left, d(250), -1);

        LinearLayout center = box(true);
        toolbar = box(false);
        center.addView(toolbar, -1, d(36));
        view = new Viewport(this);
        center.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));
        mid.addView(center, new LinearLayout.LayoutParams(0, -1, 1));

        LinearLayout right = box(true);
        right.setBackgroundColor(PANEL);
        label(right, "Inspector", BLUE);
        inspector = box(true);
        right.addView(scroll(inspector), new LinearLayout.LayoutParams(-1, 0, 1));
        mid.addView(right, d(270), -1);
        root.addView(mid, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = box(false);
        output = label(bottom, "Output: ready", TEXT);
        for (String s : new String[]{"Debugger", "Audio", "Animation", "Shader Editor"}) off(bottom, s);
        root.addView(bottom, -1, d(32));

        setContentView(root);
        add(null);
    }

    LinearLayout box(boolean vertical) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        return l;
    }

    ScrollView scroll(View child) {
        ScrollView s = new ScrollView(this);
        s.addView(child);
        return s;
    }

    TextView label(LinearLayout parent, String s, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(0, d(14));
        t.setPadding(d(8), d(5), d(8), d(5));
        parent.addView(t);
        return t;
    }

    TextView button(LinearLayout parent, String s, Runnable action) {
        TextView t = label(parent, s, TEXT);
        t.setOnClickListener(v -> action.run());
        return t;
    }

    void off(LinearLayout parent, String s) { label(parent, s, DIM); }

    void log(String s) { output.setText("Output: " + s); }

    ArrayList<Node> snapshot() {
        ArrayList<Node> c = new ArrayList<>();
        for (Node n : nodes) c.add(n.copy());
        return c;
    }

    void save() { undo.add(snapshot()); redo.clear(); }

    void history(ArrayList<ArrayList<Node>> from, ArrayList<ArrayList<Node>> to) {
        if (from.isEmpty()) return;
        to.add(snapshot());
        nodes = from.remove(from.size() - 1);
        selected = -1;
        refresh();
    }

    void add(Node source) {
        save();
        Node n = source == null ? new Node("Cube") : source.copy();
        n.name = "Cube" + (++count);
        if (source != null) n.x += 1.5f;
        nodes.add(n);
        selected = nodes.size() - 1;
        log("Added " + n.name);
        refresh();
    }

    void refresh() {
        toolbar.removeAllViews();
        for (String s : new String[]{"Select", "Move", "Scale"})
            button(toolbar, s, () -> { tool = s; refresh(); })
                    .setTextColor(tool.equals(s) ? BLUE : TEXT);
        off(toolbar, "Rotate");
        button(toolbar, "Undo", () -> history(undo, redo));
        button(toolbar, "Redo", () -> history(redo, undo));

        tree.removeAllViews();
        for (int i = 0; i < nodes.size(); i++) {
            final int index = i;
            Node n = nodes.get(i);
            LinearLayout row = box(false);
            if (i == selected) row.setBackgroundColor(0xFF3A4352);
            TextView name = button(row, "◯ " + n.name, () -> { selected = index; refresh(); });
            name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            button(row, n.visible ? "👁" : "—", () -> { save(); nodes.get(index).visible ^= true; refresh(); });
            tree.addView(row);
        }

        inspector.removeAllViews();
        if (selected >= 0) {
            Node n = nodes.get(selected);
            label(inspector, n.name, TEXT);
            field("Position X", n.x, v -> n.x = v);
            field("Position Y", n.y, v -> n.y = v);
            field("Position Z", n.z, v -> n.z = v);
            field("Size", n.size, v -> n.size = Math.max(0.1f, v));
        }
        view.invalidate();
    }

    interface Setter { void set(float v); }

    void field(String title, float value, Setter setter) {
        LinearLayout row = box(false);
        label(row, title, TEXT).setLayoutParams(new LinearLayout.LayoutParams(d(110), -2));
        EditText e = new EditText(this);
        e.setText(String.valueOf(value));
        e.setTextColor(TEXT);
        e.setTextSize(0, d(14));
        e.setBackgroundColor(FIELD);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setOnEditorActionListener((v, id, ev) -> {
            try {
                float f = Float.parseFloat(e.getText().toString());
                save();
                setter.set(f);
                refresh();
            } catch (NumberFormatException x) {
                log("Galat number");
            }
            return true;
        });
        row.addView(e, new LinearLayout.LayoutParams(0, d(34), 1));
        inspector.addView(row);
    }

    class Viewport extends View {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float lastX, lastY;

        Viewport(Context c) { super(c); }

        float sx(float x, float z) { return getWidth() / 2f + (x - z) * d(32); }

        float sy(float x, float y, float z) { return getHeight() / 2f + (x + z) * d(16) - y * d(36); }

        @Override
        protected void onDraw(Canvas c) {
            c.drawColor(0xFF343A45);
            p.setColor(0xFF555D6B);
            p.setStrokeWidth(1);
            for (int i = -8; i <= 8; i++) {
                c.drawLine(sx(i, -8), sy(i, 0, -8), sx(i, 8), sy(i, 0, 8), p);
                c.drawLine(sx(-8, i), sy(-8, 0, i), sx(8, i), sy(8, 0, i), p);
            }
            for (int i = 0; i < nodes.size(); i++) {
                Node n = nodes.get(i);
                if (!n.visible) continue;
                float r = d(22) * n.size, x = sx(n.x, n.z), y = sy(n.x, n.y, n.z);
                p.setColor(i == selected ? 0xFFFFB84D : BLUE);
                c.drawRect(x - r, y - r, x + r, y + r, p);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (selected < 0 || tool.equals("Select")) return true;
            Node n = nodes.get(selected);
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                save();
            } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                float dx = e.getX() - lastX, dy = e.getY() - lastY;
                if (tool.equals("Move")) {
                    n.x += dx / d(64) + dy / d(32);
                    n.z += dy / d(32) - dx / d(64);
                } else {
                    n.size = Math.max(0.1f, n.size - dy / d(100));
                }
                invalidate();
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                refresh();
            }
            lastX = e.getX();
            lastY = e.getY();
            return true;
        }
    }
}
