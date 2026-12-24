package pl.thyron;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import net.minecraft.text.Text;
import java.util.*;

public class ClickGui extends Screen {
    private static final int W = 640, H = 390;
    private static final int[] ACCENTS = {0xFF9D7BFF, 0xFF4EA1FF, 0xFFFF5C8A, 0xFF3DD69A};
    private static final String[] CATS = {"Combat", "Movement", "Misc", "Render"};
    // {kategoria, nazwa, ustawienia...}: t=przelacznik, s=suwak (min,max,start), m=tryb
    private static final String[][] MODS = {
        {"0", "Aim Assist", "t:Teams", "t:Ignore Friends", "m:Checks:Block Break,None", "t:Silent Aim", "m:Interpolation:Linear,Smooth"},
        {"0", "Auto Totem", "s:Swap Delay:0:10:1", "m:Factor:Health,Crystals,Fall", "t:Legit"},
        {"0", "Criticals", "m:Mode:Packet,Jump", "t:Magic Crit"},
        {"0", "Kill Aura", "s:Range:3:6:3", "t:Teams"},
        {"1", "Sprint", "t:Omni"}, {"1", "Speed", "s:Value:1:5:1"}, {"1", "Fly", "m:Mode:Vanilla,Glide"},
        {"2", "Auto Eat", "s:Hunger:1:20:14"}, {"2", "Auto Reconnect", "s:Delay:1:30:5"},
        {"3", "ESP", "t:Players", "t:Mobs"}, {"3", "Fullbright", "s:Gamma:1:10:5"}};

    private static int cat = 0;
    private final List<Hit> hits = new ArrayList<>();
    private String search = "", status = "", drag;
    private int dragX, dragMin, dragMax, scroll, maxScroll, accent;
    private boolean binding;
    private float s, ox, oy;
    private double hx, hy;
    private DrawContext c;

    private static final ShaderProgramKey AURORA = key("aurora");
    private static ShaderProgramKey key(String n) {
        return new ShaderProgramKey(Identifier.of("thyrongui", "core/" + n), VertexFormats.POSITION_TEXTURE_COLOR, Defines.EMPTY);
    }
    private static boolean shaders() { return !"false".equals(Thyron.CFG.getProperty("cfg.shaders")); }

    private void quad(ShaderProgramKey key, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        c.draw(); // najpierw wypchnij to, co czeka w DrawContext
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(key);
        Matrix4f m = c.getMatrices().peek().getPositionMatrix();
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        b.vertex(m, x0, y0, 0).texture(u0, v0).color(accent);
        b.vertex(m, x0, y1, 0).texture(u0, v1).color(accent);
        b.vertex(m, x1, y1, 0).texture(u1, v1).color(accent);
        b.vertex(m, x1, y0, 0).texture(u1, v0).color(accent);
        BufferRenderer.drawWithGlobalProgram(b.end());
        RenderSystem.disableBlend();
    }

    private record Hit(int x, int y, int w, int h, Runnable run) {}

    public ClickGui() { super(Text.literal("Thyron")); }

    private static int shade(int col, float k) {
        int r = Math.min(255, (int) ((col >> 16 & 255) * k)), g = Math.min(255, (int) ((col >> 8 & 255) * k)), b = Math.min(255, (int) ((col & 255) * k));
        return col & 0xFF000000 | r << 16 | g << 8 | b;
    }
    // jasniejsza gora i ciemniejszy dol daja efekt wypuklosci
    private void box(int x, int y, int w, int h, int r, int col) {
        for (int i = 0; i < h; i++) {
            int d = Math.min(i, h - 1 - i), in = d < r ? r - (int) Math.sqrt(r * r - (r - d) * (r - d)) : 0;
            float k = i == 0 ? 1.7f : 1.25f - 0.45f * i / h;
            c.fill(x + in, y + i, x + w - in, y + i + 1, shade(col, k));
        }
    }
    private void shadow(int x, int y, int w, int h, int r, int depth) {
        for (int i = depth; i > 0; i--) box(x - i / 2, y + i, w + i, h, r + i / 2, 0x22000000);
    }
    private void text(String t, int x, int y, int col) { c.drawText(textRenderer, t, x, y, col, false); }
    private void hit(int x, int y, int w, int h, Runnable run) { hits.add(new Hit(x, y, w, h, run)); }
    private void toggle(String key, int x, int y) {
        boolean on = Thyron.on(key);
        box(x, y, 20, 11, 5, on ? accent : 0xFF2C2B42);
        box(on ? x + 11 : x + 2, y + 3, 7, 7, 3, 0x66000000);
        box(on ? x + 11 : x + 2, y + 2, 7, 7, 3, on ? 0xFFFFFFFF : 0xFF77758F);
        hit(x - 4, y - 4, 28, 19, () -> Thyron.CFG.setProperty(key, "" + !on));
    }
    private void button(String t, int x, int y, int w, Runnable run) {
        box(x, y + 2, w, 18, 5, 0xFF07070D);
        box(x, y, w, 18, 5, 0xFF2D2C47);
        text(t, x + (w - textRenderer.getWidth(t)) / 2, y + 5, 0xFFD8D6EC);
        hit(x, y, w, 18, run);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        c = ctx;
        hits.clear();
        accent = ACCENTS[Thyron.num("accent", 0) % ACCENTS.length];
        s = Math.min((width - 20f) / W, (height - 20f) / H) * 0.95f;
        ox = (width - W * s) / 2;
        oy = (height - H * s) / 2;
        hx = (mx - ox) / s;
        hy = (my - oy) / s;
        c.fill(0, 0, width, height, 0x55000000);
        c.getMatrices().push();
        c.getMatrices().translate(ox, oy, 0);
        c.getMatrices().scale(s, s, 1);

        shadow(0, 0, W, H, 12, 16);
        for (int i = 7; i > 0; i--) box(i, i, W, H, 12, shade(accent, 0.55f - i * 0.04f));
        box(-1, -1, W + 2, H + 2, 13, accent);
        box(0, 0, W, H, 12, 0xF5121222);
        if (shaders()) quad(AURORA, 0, 0, W, H, -W / 2f, -H / 2f, W / 2f, H / 2f);
        c.fill(130, 1, 131, H - 1, 0xFF26253C);
        c.fill(131, 34, W, 35, 0xFF26253C);

        box(10, 9, 18, 18, 5, accent);
        text("T", 16, 14, 0xFFFFFFFF);
        text("Thyron", 34, 14, 0xFFFFFFFF);
        text("Main", 12, 44, 0xFF6E6C88);
        for (int i = 0; i < CATS.length; i++) {
            int y = 58 + i * 24, n = i;
            if (i == cat) { box(8, y, 114, 20, 6, 0xFF24233A); c.fill(10, y + 5, 12, y + 15, accent); }
            text(CATS[i], 18, y + 6, i == cat ? 0xFFFFFFFF : 0xFF9C9AB8);
            hit(8, y, 114, 20, () -> { cat = n; scroll = 0; search = ""; });
        }
        button(shaders() ? "Shadery: ON" : "Shadery: OFF", 10, H - 94, 110, () -> Thyron.CFG.setProperty("cfg.shaders", "" + !shaders()));
        button("Kolor", 10, H - 72, 110, () -> Thyron.CFG.setProperty("accent", "" + (Thyron.num("accent", 0) + 1) % ACCENTS.length));
        String key = InputUtil.fromKeyCode(Thyron.num("bind", 344), 0).getLocalizedText().getString();
        button(binding ? "..." : key, 10, H - 50, 110, () -> binding = true);
        text(status, 12, H - 22, 0xFF6E6C88);

        text(CATS[cat], 142, 14, 0xFFFFFFFF);
        box(264, 8, 150, 19, 6, 0xFF1C1B2E);
        text(search.isEmpty() ? "Search..." : search + "_", 271, 14, 0xFF8583A0);
        button("Profil " + Thyron.profile, 422, 9, 66, () -> {
            Thyron.profile = Thyron.profile % 3 + 1;
            Thyron.load();
            status = "Profil " + Thyron.profile;
        });
        button("Save", 494, 9, 44, () -> status = Thyron.save() ? "Zapisano" : "Blad zapisu");
        button("Load", 544, 9, 44, () -> status = Thyron.load() ? "Wczytano" : "Brak configu");
        button("x", 612, 9, 18, this::close);

        cards();
        c.getMatrices().pop();
    }

    private void cards() {
        int fixed = hits.size();
        c.enableScissor((int) ox, (int) (oy + 36 * s), (int) (ox + W * s), (int) (oy + (H - 4) * s));
        int[] colY = {42 - scroll, 42 - scroll};
        for (String[] m : MODS) {
            if (search.isEmpty() ? Integer.parseInt(m[0]) != cat : !m[1].toLowerCase().contains(search.toLowerCase())) continue;
            int col = colY[0] <= colY[1] ? 0 : 1, x = 138 + col * 249, h = 30 + (m.length - 2) * 22;
            int base = colY[col];
            final int y = hx >= x && hx < x + 243 && hy >= base && hy < base + h ? base - 2 : base;
            shadow(x, y, 243, h, 8, 6);
            box(x, y, 243, h, 8, 0xFF3A3960);
            box(x + 1, y + 1, 241, h - 2, 7, 0xFF181829);
            text(m[1], x + 10, y + 10, 0xFFFFFFFF);
            toggle(m[1], x + 213, y + 8);
            c.fill(x + 8, y + 25, x + 235, y + 26, 0xFF26253C);
            for (int i = 2; i < m.length; i++) {
                String[] p = m[i].split(":");
                String k = m[1] + "." + p[1];
                int ry = y + 30 + (i - 2) * 22;
                text(p[1], x + 10, ry + 5, 0xFFB9B7D0);
                if (p[0].equals("t")) {
                    toggle(k, x + 213, ry + 4);
                } else if (p[0].equals("m")) {
                    String[] opts = p[2].split(",");
                    int idx = Thyron.num(k, 0) % opts.length;
                    button(opts[idx], x + 133, ry, 100, () -> Thyron.CFG.setProperty(k, "" + (idx + 1) % opts.length));
                } else {
                    int min = Integer.parseInt(p[2]), max = Integer.parseInt(p[3]);
                    int v = Thyron.num(k, Integer.parseInt(p[4])), fillW = 80 * (v - min) / (max - min);
                    box(x + 125, ry + 8, 80, 3, 1, 0xFF2C2B42);
                    box(x + 125, ry + 8, fillW, 3, 1, accent);
                    box(x + 122 + fillW, ry + 6, 7, 7, 3, 0xFFFFFFFF);
                    text("" + v, x + 215, ry + 5, 0xFFFFFFFF);
                    hit(x + 120, ry + 1, 90, 18, () -> { drag = k; dragX = x + 125; dragMin = min; dragMax = max; });
                }
            }
            colY[col] += h + 8;
        }
        c.disableScissor();
        maxScroll = Math.max(0, Math.max(colY[0], colY[1]) + scroll - H);
        for (int i = hits.size() - 1; i >= fixed; i--) {
            Hit h = hits.get(i);
            if (h.y < 34 || h.y > H - 10) hits.remove(i);
        }
    }

    private void slide(double mx) {
        double f = Math.clamp(((mx - ox) / s - dragX) / 80, 0, 1);
        Thyron.CFG.setProperty(drag, "" + (dragMin + (int) Math.round(f * (dragMax - dragMin))));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        double x = (mx - ox) / s, y = (my - oy) / s;
        for (Hit h : hits) {
            if (x >= h.x && x < h.x + h.w && y >= h.y && y < h.y + h.h) {
                h.run.run();
                if (drag != null) slide(mx);
                return true;
            }
        }
        return false;
    }
    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag != null) slide(mx);
        return drag != null;
    }
    @Override
    public boolean mouseReleased(double mx, double my, int button) { drag = null; return true; }
    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.clamp(scroll - (int) (v * 20), 0, maxScroll);
        return true;
    }
    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (binding) {
            if (key != 256) Thyron.CFG.setProperty("bind", "" + key);
            binding = false;
            return true;
        }
        if (key == 259 && !search.isEmpty()) { search = search.substring(0, search.length() - 1); return true; }
        return super.keyPressed(key, scan, mods);
    }
    @Override
    public boolean charTyped(char ch, int mods) {
        if (!binding && search.length() < 18) { search += ch; scroll = 0; }
        return true;
    }
    @Override
    public void close() { Thyron.save(); super.close(); }
    @Override
    public boolean shouldPause() { return false; }
}
