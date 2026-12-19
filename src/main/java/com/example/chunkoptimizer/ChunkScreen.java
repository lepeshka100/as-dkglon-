package com.example.chunkoptimizer;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ChunkScreen extends Screen {
    public ChunkScreen() {
        super(Component.literal("Chunk-optimizer"));
    }

    private static Component toggleLabel() {
        return Component.literal("Оптимизация: " + (ChunkConfig.enabled ? "ВКЛ" : "ВЫКЛ"));
    }

    private static Component slotLabel() {
        return Component.literal("Слот копья: " + (ChunkConfig.slot == 0 ? "авто" : String.valueOf(ChunkConfig.slot)));
    }

    private static Component reachLabel() {
        return Component.literal("Дальность удара: " + ChunkConfig.reach);
    }

    private static final double[] REACHES = {3.5, 4.0, 4.5, 5.0, 5.5, 6.0};

    @Override
    protected void init() {
        int x = this.width / 2 - 100;
        int y = this.height / 2 - 40;

        this.addRenderableWidget(Button.builder(toggleLabel(), b -> {
            ChunkConfig.enabled = !ChunkConfig.enabled;
            b.setMessage(toggleLabel());
            ChunkConfig.save();
        }).bounds(x, y, 200, 20).build());

        this.addRenderableWidget(Button.builder(slotLabel(), b -> {
            ChunkConfig.slot = (ChunkConfig.slot + 1) % 10;
            b.setMessage(slotLabel());
            ChunkConfig.save();
        }).bounds(x, y + 30, 200, 20).build());

        this.addRenderableWidget(Button.builder(reachLabel(), b -> {
            int next = 0;
            for (int i = 0; i < REACHES.length; i++) {
                if (REACHES[i] > ChunkConfig.reach + 1e-9) { next = i; break; }
            }
            ChunkConfig.reach = REACHES[next];
            b.setMessage(reachLabel());
            ChunkConfig.save();
        }).bounds(x, y + 60, 200, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Готово"), b -> this.onClose())
            .bounds(x, y + 100, 200, 20).build());
    }
}
