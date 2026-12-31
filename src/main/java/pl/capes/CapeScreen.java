package pl.capes;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.util.List;

public class CapeScreen extends Screen {
    private static final int[] PALETTE = {
            0xFF000000, 0xFF555555, 0xFFAAAAAA, 0xFFFFFFFF,
            0xFFB02E26, 0xFFF9801D, 0xFFFED83D, 0xFF80C71F,
            0xFF5E7C16, 0xFF3AB3DA, 0xFF3C44AA, 0xFF8932B8,
            0xFFC74EBD, 0xFFF38BAA, 0xFF835432, 0xFF169C9C};
    private static final int PER_PAGE = 6, CELL = 10, TOP = 30;
    private int page, color = PALETTE[4], left;
    private boolean confirmDelete, dirty;
    private String message = "Przeciągnij PNG/JPG na okno gry, aby wgrać";

    public CapeScreen() {
        super(Component.literal("Capes+"));
    }

    private Button button(String text, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        left = width / 2 - 170;
        List<CapeLibrary.Cape> capes = CapeLibrary.CAPES;
        page = Math.max(0, Math.min(page, (capes.size() - 1) / PER_PAGE));
        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < capes.size(); i++) {
            CapeLibrary.Cape c = capes.get(page * PER_PAGE + i);
            String label = (c == CapeLibrary.selected ? "> " : "") + c.name();
            button(font.plainSubstrByWidth(label, 100), left, TOP + i * 22, 110, () -> {
                saveCurrent();
                CapeLibrary.select(c);
                refresh();
            });
        }
        button("<", left, TOP + 134, 54, () -> { page--; refresh(); });
        button(">", left + 56, TOP + 134, 54, () -> { page++; refresh(); });

        EditBox hex = new EditBox(font, left + 230, TOP + 148, 60, 14, Component.literal("hex"));
        hex.setMaxLength(6);
        hex.setHint(Component.literal("RRGGBB"));
        hex.setResponder(t -> {
            if (t.matches("[0-9a-fA-F]{6}")) color = 0xFF000000 | Integer.parseInt(t, 16);
        });
        addRenderableWidget(hex);

        int y = TOP + 166;
        button("Otwórz folder", left, y, 110, () -> Util.getPlatform().openPath(CapeLibrary.DIR));
        button("Nowa", left + 115, y, 110, () -> {
            saveCurrent();
            CapeLibrary.select(CapeLibrary.createBlank());
            refresh();
        });
        button("Wypełnij kolorem", left + 230, y, 110, this::fillAll);
        button("Zapisz", left, y + 22, 110, () -> { saveCurrent(); message = "Zapisano"; });
        button(confirmDelete ? "Na pewno usunąć?" : "Usuń", left + 115, y + 22, 110, () -> {
            if (CapeLibrary.selected == null) return;
            if (confirmDelete) {
                CapeLibrary.delete(CapeLibrary.selected);
                dirty = false;
            }
            confirmDelete = !confirmDelete;
            rebuildWidgets();
        });
        button("Bez peleryny", left + 230, y + 22, 110, () -> {
            saveCurrent();
            CapeLibrary.select(null);
            refresh();
        });
    }

    private void refresh() {
        confirmDelete = false;
        rebuildWidgets();
    }

    private void saveCurrent() {
        if (dirty && CapeLibrary.selected != null) CapeLibrary.selected.save();
        dirty = false;
    }

    private void fillAll() {
        CapeLibrary.Cape c = CapeLibrary.selected;
        if (c == null) return;
        for (int x = 0; x < 10; x++)
            for (int y = 0; y < 16; y++) c.paint(x, y, color);
        dirty = true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, "Capes+ | " + message, width / 2, 10, 0xFFFFFFFF);
        CapeLibrary.Cape c = CapeLibrary.selected;
        if (c != null) {
            for (int x = 0; x < 10; x++)
                for (int y = 0; y < 16; y++) {
                    int px = left + 120 + x * CELL, py = TOP + y * CELL;
                    g.fill(px, py, px + CELL - 1, py + CELL - 1, c.get(x, y));
                }
            int s = c.scale();
            g.blit(RenderPipelines.GUI_TEXTURED, c.id, left + 230, TOP, s, s,
                    40, 64, 10 * s, 16 * s, 64 * s, 32 * s);
        }
        for (int i = 0; i < PALETTE.length; i++) {
            int px = left + 230 + (i % 4) * 15, py = TOP + 72 + (i / 4) * 15;
            g.fill(px, py, px + 14, py + 14, PALETTE[i]);
        }
        g.fill(left + 295, TOP + 148, left + 309, TOP + 162, color);
    }

    private boolean useMouse(double mx, double my, int btn) {
        int gx = (int) Math.floor((mx - left - 120) / CELL), gy = (int) Math.floor((my - TOP) / CELL);
        CapeLibrary.Cape c = CapeLibrary.selected;
        if (c != null && gx >= 0 && gx < 10 && gy >= 0 && gy < 16) {
            if (btn == 1) color = c.get(gx, gy);       // prawy: pobierz kolor
            else {
                c.paint(gx, gy, color);
                dirty = true;
            }
            return true;
        }
        int px = (int) Math.floor((mx - left - 230) / 15), py = (int) Math.floor((my - TOP - 72) / 15);
        if (px >= 0 && px < 4 && py >= 0 && py < 4) {
            color = PALETTE[py * 4 + px];
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        return useMouse(e.x(), e.y(), e.button()) || super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        return useMouse(e.x(), e.y(), e.button()) || super.mouseDragged(e, dx, dy);
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        saveCurrent();
        for (Path p : paths) {
            CapeLibrary.Cape c = CapeLibrary.importFile(p);
            if (c != null) {
                CapeLibrary.select(c);
                message = "Wgrano: " + c.name();
            } else message = "Nie udało się wczytać (użyj PNG lub JPG)";
        }
        refresh();
    }

    @Override
    public void removed() {
        saveCurrent();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
