package com.example.chunkoptimizer;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public class ChunkOptimizerMod implements ClientModInitializer {
    private static boolean openMenu = false;
    private static boolean pendingRestore = false;
    private static int previousSlot = 0;
    private static boolean wasAttackDown = false;

    /** Ближе этой дистанции работает обычный удар, дальше включается дальность копья */
    private static final double VANILLA_REACH = 3.0;

    @Override
    public void onInitializeClient() {
        ChunkConfig.load();

        // /chunkopt -> меню, /chunkopt on|off -> быстрое переключение
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("chunkopt")
                .executes(ctx -> { openMenu = true; return Command.SINGLE_SUCCESS; })
                .then(ClientCommandManager.literal("on").executes(ctx -> {
                    ChunkConfig.enabled = true; ChunkConfig.save();
                    ctx.getSource().sendFeedback(Component.literal("Оптимизация: ВКЛ"));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(ClientCommandManager.literal("off").executes(ctx -> {
                    ChunkConfig.enabled = false; ChunkConfig.save();
                    ctx.getSource().sendFeedback(Component.literal("Оптимизация: ВЫКЛ"));
                    return Command.SINGLE_SUCCESS;
                }))));

        // Обычный удар по цели в прицеле: меняем слот на копьё до отправки пакета атаки
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (ChunkConfig.enabled
                && hand == InteractionHand.MAIN_HAND
                && player == Minecraft.getInstance().player) {
                trySwap(player);
            }
            return InteractionResult.PASS;
        });

        // Начало тика: на нажатие ЛКМ ищем цель на дальности копья
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            boolean down = client.options.keyAttack.isDown();
            boolean pressed = down && !wasAttackDown;
            wasAttackDown = down;
            if (!pressed || !ChunkConfig.enabled) return;
            if (client.screen != null || client.player == null || client.level == null || client.gameMode == null) return;
            // если в прицеле уже есть сущность, всё сделает обычный удар + свап выше
            if (client.hitResult != null && client.hitResult.getType() == HitResult.Type.ENTITY) return;

            Player player = client.player;
            Inventory inv = player.getInventory();
            int target = findSpear(inv);
            if (target < 0 || target == inv.getSelectedSlot()) return; // копья нет или оно уже в руке

            Entity victim = findFarEntity(client, ChunkConfig.reach);
            if (victim == null) return;

            trySwap(player);
            client.gameMode.attack(player, victim);
            player.swing(InteractionHand.MAIN_HAND);
            while (client.options.keyAttack.consumeClick()) { /* съедаем клик, чтобы не было двойного удара */ }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (openMenu) {
                openMenu = false;
                client.setScreen(new ChunkScreen());
            }
            if (pendingRestore && client.player != null) {
                client.player.getInventory().setSelectedSlot(previousSlot);
                pendingRestore = false;
            }
        });
    }

    private static Entity findFarEntity(Minecraft mc, double reach) {
        Player p = mc.player;
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(reach));
        AABB area = p.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);

        Entity best = null;
        double bestDist = reach * reach;
        double minDist = VANILLA_REACH * VANILLA_REACH;
        for (Entity e : mc.level.getEntities(p, area, x -> !x.isSpectator() && x.isPickable())) {
            Optional<Vec3> hit = e.getBoundingBox().inflate(0.1).clip(eye, end);
            if (hit.isEmpty()) continue;
            double d = eye.distanceToSqr(hit.get());
            if (d > minDist && d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        if (best == null) return null;

        // не бьём сквозь стены
        HitResult block = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (block.getType() != HitResult.Type.MISS && eye.distanceToSqr(block.getLocation()) < bestDist) {
            return null;
        }
        return best;
    }

    private static void trySwap(Player player) {
        Inventory inv = player.getInventory();
        int current = inv.getSelectedSlot();
        int target = findSpear(inv);
        if (target < 0 || target == current) return;
        if (!pendingRestore) previousSlot = current;
        inv.setSelectedSlot(target);
        pendingRestore = true;
    }

    private static int findSpear(Inventory inv) {
        if (ChunkConfig.slot >= 1 && ChunkConfig.slot <= 9) {
            int s = ChunkConfig.slot - 1;
            return inv.getItem(s).isEmpty() ? -1 : s;
        }
        for (int i = 0; i < 9; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().endsWith("spear")) {
                return i;
            }
        }
        return -1;
    }
}
