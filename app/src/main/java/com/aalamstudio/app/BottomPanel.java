package com.aalamstudio.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Editor ka neeche wala hissa. Naap photo ke (1672 x 298). */
public class BottomPanel extends View {
    private static final int BG = 0xFF10131C, PANEL = 0xFF1B202C, FIELD = 0xFF0D1018, TILE = 0xFF2A3040,
            INK = 0xFFE5E7EB, DIM = 0xFF8B93A7, BLUE = 0xFF2F9BFF, PURPLE = 0xFF9B4DFF, GREEN = 0xFF7CFC54;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Canvas c;

    public BottomPanel(Context context) { super(context); }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Math.round(w * 298 / 1672f));
    }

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

    private void field(float y, String label, String value, boolean arrow) {
        text(label, 1360, y + 6, 16, INK, false);
        box(arrow ? 1495 : 1520, y - 12, 1649, y + 12, FIELD);
        text(value, arrow ? 1501 : 1526, y + 6, 16, INK, false);
        if (arrow) {
            line(1632, y - 2, 1637, y + 3, INK, 2);
            line(1637, y + 3, 1642, y - 2, INK, 2);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        c = canvas;
        c.save();
        c.scale(getWidth() / 1672f, getWidth() / 1672f);
        box(0, 0, 1672, 298, BG);
        project();
        animation();
        settings();
        c.restore();
    }

    private void project() {
        box(8, 8, 711, 294, PANEL);
        box(8, 8, 133, 43, 0xFF17457F);
        folder(19, 18, 0xFFFFFFFF);
        text("Project", 50, 32, 17, 0xFFFFFFFF, true);
        box(154, 17, 172, 35, INK);
        text("!", 161, 32, 16, PANEL, true);
        text("Console", 184, 32, 17, INK, true);
        circle(294, 26, 10, INK);
        poly(PANEL, 291, 20, 300, 26, 291, 32);
        text("Animation", 313, 32, 17, INK, true);
        circle(437, 26, 10, INK);
        line(437, 19, 437, 26, PANEL, 2.5f);
        line(437, 26, 443, 29, PANEL, 2.5f);
        text("Timeline", 457, 32, 17, INK, true);

        box(10, 51, 168, 81, 0xFF232938);
        folder(18, 59, 0xFFC3C8D4);
        text("Assets  \u25B8", 47, 72, 16, INK, false);
        String[] folders = {"Models", "Materials", "Textures", "Prefabs", "Scenes", "Scripts", "Sounds"};
        for (int i = 0; i < folders.length; i++) {
            float y = 97 + i * 26.2f;
            folder(39, y - 8, 0xFFF5B325);
            text(folders[i], 67, y + 5, 16, INK, false);
        }

        String[] names = {"Player.fbx", "Tree.fbx", "Rock.fbx", "House.fbx", "Skybox",
                "Coin.png", "Health.png", "Button.png", "Explosion.prefab", "Enemy.fbx"};
        float[] left = {195, 298, 400, 502, 603};
        for (int i = 0; i < names.length; i++) {
            float x = left[i % 5], y = i < 5 ? 64 : 173;
            box(x, y, x + 89, y + 79, TILE);
            art(i, x + 44, y + 40);
            p.setTextSize(15);
            p.setTypeface(Typeface.DEFAULT);
            text(names[i], x + 44 - p.measureText(names[i]) / 2, y + 96, 15, INK, false);
        }
    }

    private void art(int i, float x, float y) {
        switch (i) {
            case 0:
                circle(x, y - 22, 9, 0xFFE8B48C);
                box(x - 12, y - 14, x + 12, y + 8, 0xFFC62828);
                box(x - 10, y + 8, x - 2, y + 32, 0xFF263238);
                box(x + 2, y + 8, x + 10, y + 32, 0xFF263238);
                break;
            case 1:
                box(x - 4, y + 6, x + 4, y + 32, 0xFF8D5A2B);
                circle(x, y - 10, 20, 0xFF43A047);
                circle(x - 13, y + 2, 13, 0xFF388E3C);
                circle(x + 13, y + 2, 13, 0xFF66BB6A);
                break;
            case 2:
                poly(0xFF9AA0A6, x - 32, y + 20, x - 18, y - 12, x + 6, y - 22, x + 30, y + 2, x + 24, y + 22);
                poly(0xFF6F757C, x + 6, y - 22, x + 30, y + 2, x + 24, y + 22, x + 2, y + 6);
                break;
            case 3:
                box(x - 24, y - 4, x + 24, y + 28, 0xFF8D5A2B);
                poly(0xFF5D4037, x - 32, y - 2, x, y - 30, x + 32, y - 2);
                box(x - 16, y + 6, x - 4, y + 18, 0xFFFFC107);
                box(x + 6, y + 6, x + 18, y + 28, 0xFF3E2723);
                break;
            case 4:
                poly(0xFF9ED8FF, x, y - 30, x + 28, y - 16, x, y - 2, x - 28, y - 16);
                poly(0xFF4FA8F0, x - 28, y - 16, x, y - 2, x, y + 30, x - 28, y + 16);
                poly(0xFF2F80D0, x + 28, y - 16, x, y - 2, x, y + 30, x + 28, y + 16);
                break;
            case 5:
                circle(x, y, 26, 0xFFE0A100);
                circle(x, y, 19, 0xFFFFCC33);
                box(x - 4, y - 12, x + 4, y + 12, 0xFFE0A100);
                break;
            case 6:
                circle(x - 12, y - 8, 15, 0xFFE53935);
                circle(x + 12, y - 8, 15, 0xFFE53935);
                poly(0xFFE53935, x - 26, y - 3, x + 26, y - 3, x, y + 27);
                break;
            case 7:
                box(x - 27, y - 27, x + 27, y + 27, 0xFF1E88E5);
                poly(0xFFFFFFFF, x - 9, y - 14, x + 15, y, x - 9, y + 14);
                break;
            case 8:
                float[] star = new float[32];
                for (int k = 0; k < 16; k++) {
                    double a = k * Math.PI / 8;
                    float r = k % 2 == 0 ? 33 : 15;
                    star[2 * k] = x + (float) Math.cos(a) * r;
                    star[2 * k + 1] = y + (float) Math.sin(a) * r;
                }
                poly(0xFFFF7A00, star);
                circle(x, y, 13, 0xFFFFE066);
                break;
            default:
                poly(0xFF8E1B1B, x - 26, y - 30, x - 8, y - 14, x - 22, y - 8);
                poly(0xFF8E1B1B, x + 26, y - 30, x + 8, y - 14, x + 22, y - 8);
                circle(x, y + 4, 26, 0xFFD32F2F);
                circle(x - 9, y - 2, 5, 0xFFFFEB3B);
                circle(x + 9, y - 2, 5, 0xFFFFEB3B);
                box(x - 13, y + 12, x + 13, y + 18, 0xFF3E0000);
        }
    }

    private void animation() {
        box(718, 8, 1328, 294, PANEL);
        circle(731, 17, 4, INK);
        line(721, 24, 741, 24, INK, 3);
        line(731, 22, 731, 30, INK, 3);
        line(731, 29, 725, 38, INK, 3);
        line(731, 29, 737, 38, INK, 3);
        text("PlayerAnimation", 755, 32, 17, INK, false);
        cross(1310, 27);

        line(730, 57, 730, 74, INK, 3);
        poly(INK, 748, 57, 734, 65, 748, 74);
        poly(INK, 787, 57, 771, 65, 787, 74);
        poly(INK, 811, 57, 828, 65, 811, 74);
        poly(INK, 851, 57, 865, 65, 851, 74);
        line(868, 57, 868, 74, INK, 3);
        for (float x : new float[]{898, 909, 924, 934}) line(x, 58, x, 73, DIM, 3);
        for (float x : new float[]{968, 1006}) {
            box(x - 8, 57, x + 8, 73, INK);
            circle(x, 65, 4, PANEL);
        }
        box(1227, 53, 1320, 77, FIELD);
        text("0:00 / 0:02.00", 1232, 71, 15, INK, true);

        line(720, 88, 1326, 88, TILE, 1.5f);
        String[] times = {"0:00", "0:00.50", "0:01.00", "0:01.50", "0:02.00"};
        float[] labelX = {881, 966, 1068, 1167, 1266};
        float[] keys = {877, 959, 1061, 1194, 1291};
        for (int i = 0; i < 5; i++) {
            text(times[i], labelX[i], 111, 15, INK, false);
            line(keys[i], 120, keys[i], 290, TILE, 1.5f);
        }
        String[] tracks = {"Position", "Rotation", "Scale"};
        int[] colors = {BLUE, PURPLE, GREEN};
        for (int i = 0; i < 3; i++) {
            float y = 150 + i * 36.5f;
            line(724, y + 18, 1324, y + 18, TILE, 1.5f);
            box(732, y - 6, 743, y + 6, colors[i]);
            text(tracks[i], 750, y + 5, 16, INK, false);
            diamond(850, y, 6, DIM);
            line(877, y, 1291, y, colors[i], 3);
            for (float x : keys) diamond(x, y, 8, colors[i]);
        }
        line(876, 90, 876, 286, BLUE, 3);
    }

    private void settings() {
        box(1337, 0, 1668, 127, PANEL);
        circle(1372, 22, 11, 0xFFF5B325);
        poly(FIELD, 1372, 22, 1372, 11, 1383, 22);
        poly(FIELD, 1372, 22, 1372, 33, 1361, 22);
        text("Rigidbody", 1404, 28, 17, INK, true);
        circle(1640, 22, 10, DIM);
        text("?", 1636, 28, 15, PANEL, true);
        field(54, "Mass", "1", false);
        field(82, "Drag", "0", false);
        field(110, "Angular Drag", "0.05", false);

        box(1337, 133, 1668, 294, PANEL);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            circle(1372 + (float) Math.cos(a) * 9, 151 + (float) Math.sin(a) * 9, 3.5f, INK);
        }
        circle(1372, 151, 9, INK);
        circle(1372, 151, 4, PANEL);
        text("Project Settings", 1404, 157, 17, INK, true);
        cross(1645, 151);
        field(187, "Resolution", "1920 \u00D7 1080", true);
        field(216, "FPS", "60", true);
        field(245, "Quality", "High", true);
        box(1361, 264, 1380, 283, BLUE);
        line(1365, 273, 1369, 278, 0xFFFFFFFF, 2.5f);
        line(1369, 278, 1377, 269, 0xFFFFFFFF, 2.5f);
        text("VSync", 1388, 279, 16, INK, false);
    }
}
