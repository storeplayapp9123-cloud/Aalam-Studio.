package com.aalamstudio.app;

import android.os.Bundle;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.nio.file.Files;

/** Debug, Debugger aur Shader Editor ki screen. */
public class ToolScreenActivity extends DesktopActivity {
    private File root, file;
    private JSONObject scene;
    private LinearLayout page;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new File(getIntent().getStringExtra("root"));
        file = new File(root, "scene.json");
        String mode = getIntent().getStringExtra("mode");
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(0xFF1D2229);
        s.addView(page);
        setContentView(s);
        text(mode);
        try {
            scene = new JSONObject(new String(Files.readAllBytes(file.toPath()), "UTF-8"));
            if (mode.equals("Debug")) debug();
            else if (mode.equals("Debugger")) debugger();
            else shader();
        } catch (Exception e) {
            text("scene.json me galti: " + e.getMessage());
        }
    }

    private void text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(0xFFE0E0E0);
        t.setPadding(20, 12, 20, 12);
        page.addView(t);
    }

    private Button button(String s, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(v -> r.run());
        page.addView(b);
        return b;
    }

    private void save() {
        try {
            Files.write(file.toPath(), scene.toString(2).getBytes("UTF-8"));
            Toast.makeText(this, "Save ho gaya", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Save fail: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void debug() throws Exception {
        JSONObject s = scene.optJSONObject("settings");
        if (s == null) scene.put("settings", s = new JSONObject());
        choice(s, "fps", "30", "60", "120");
        choice(s, "quality", "Low", "High");
    }

    private void choice(JSONObject s, String key, String... values) {
        text(key);
        for (String value : values)
            button(value, () -> {
                try { s.put(key, value); } catch (Exception ignored) { }
                save();
            });
    }

    private void debugger() throws Exception {
        JSONArray a = scene.getJSONArray("objects");
        text("Objects: " + a.length());
        int problems = 0;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            if (o.optString("type").equals("model")
                    && !new File(root, "models/" + o.optString("file")).exists()) {
                text("Object " + (i + 1) + ": model file nahi mili " + o.optString("file"));
                problems++;
            }
        }
        if (scene.optJSONObject("player") == null) {
            text("Player nahi hai");
            problems++;
        }
        String code = scene.optString("script").trim();
        if (!code.isEmpty() && !code.startsWith("extends")) {
            text("Script 'extends Node' se shuru honi chahiye");
            problems++;
        }
        text(problems == 0 ? "Koi dikkat nahi mili" : "Dikkatein: " + problems);
    }

    private void shader() throws Exception {
        JSONArray a = scene.getJSONArray("objects");
        EditText code = new EditText(this);
        code.setTextColor(0xFFFFFFFF);
        code.setMinLines(6);
        code.setText("shader_type spatial;\nvoid fragment() {\n    ALBEDO = vec3(1.0, 0.5, 0.0);\n}\n");
        page.addView(code);
        button("Chamakta rang (preset)", () -> code.setText(
                "shader_type spatial;\nvoid fragment() {\n    ALBEDO = vec3(abs(sin(TIME)), 0.3, 1.0);\n}\n"));
        text("Kis object par lagana hai?");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            if (o.optString("type").equals("model")) continue;
            button((i + 1) + ". " + o.optString("type"), () -> {
                try { o.put("shader", code.getText().toString()); } catch (Exception ignored) { }
                save();
            });
        }
    }
}
