package pro.pulsevisual.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.MathHelper;
import pro.pulsevisual.config.PulseConfig;

import java.util.Random;

public final class ExtraModules {
    private static final Random RANDOM = new Random();

    // AutoTotem state
    private static int savedTotemSlot = -1;
    private static long lastTotemSwapMs = 0L;

    // AntiAFK state
    private static int afkTick = 0;

    private ExtraModules() {}

    public static void reset() {
        savedTotemSlot = -1;
        afkTick = 0;
    }

    public static void onClientTick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) return;
        PulseConfig cfg = PulseConfig.INSTANCE;

        // 1. Removals (tick-safe)
        if (cfg.removals) {
            if (cfg.remNausea && client.player.hasStatusEffect(StatusEffects.NAUSEA)) client.player.removeStatusEffect(StatusEffects.NAUSEA);
            if (cfg.remBlindness && client.player.hasStatusEffect(StatusEffects.BLINDNESS)) client.player.removeStatusEffect(StatusEffects.BLINDNESS);
            if (cfg.remDarkness && client.player.hasStatusEffect(StatusEffects.DARKNESS)) client.player.removeStatusEffect(StatusEffects.DARKNESS);
        }

        // 2. AntiAFK
        if (cfg.antiAfk) {
            afkTick++;
            if (afkTick >= Math.max(20, cfg.antiAfkInterval)) {
                afkTick = 0;
                float yaw = client.player.getYaw() + (RANDOM.nextFloat() - 0.5f) * 4.0f;
                float pitch = MathHelper.clamp(client.player.getPitch() + (RANDOM.nextFloat() - 0.5f) * 2.0f, -90f, 90f);
                client.player.setYaw(yaw);
                client.player.setPitch(pitch);
                if (client.player.isOnGround() && RANDOM.nextBoolean()) {
                    client.player.jump();
                }
            }
        } else {
            afkTick = 0;
        }

        // 3. AutoTotem
        if (cfg.autoTotem) {
            handleAutoTotem(client, cfg);
        } else {
            savedTotemSlot = -1;
        }

    }

    private static void handleAutoTotem(MinecraftClient client, PulseConfig cfg) {
        long now = System.currentTimeMillis();
        if (now - lastTotemSwapMs < 350L) return;
        if (cfg.totemSkipEating && client.player.isUsingItem() && client.player.getActiveItem().get(DataComponentTypes.FOOD) != null) return;

        float hp = client.player.getHealth() + client.player.getAbsorptionAmount();
        ItemStack offhand = client.player.getOffHandStack();
        boolean holdingTotem = !offhand.isEmpty() && offhand.isOf(Items.TOTEM_OF_UNDYING);

        if (hp <= cfg.totemHealth) {
            if (holdingTotem && (!cfg.totemPreferPlain || !offhand.hasGlint())) return;
            int slot = findTotemSlot(client, cfg.totemPreferPlain);
            if (slot == -1 && !holdingTotem) slot = findTotemSlot(client, false);
            if (slot != -1) {
                if (cfg.totemReturnItem && savedTotemSlot == -1 && !offhand.isEmpty()) savedTotemSlot = slot;
                swapToOffhand(client, slot);
                lastTotemSwapMs = now;
            }
        } else if (hp >= cfg.totemHealth + 1.0f && cfg.totemReturnItem && savedTotemSlot != -1 && (offhand.isEmpty() || holdingTotem)) {
            swapToOffhand(client, savedTotemSlot);
            savedTotemSlot = -1;
            lastTotemSwapMs = now;
        }
    }

    private static int findTotemSlot(MinecraftClient client, boolean plainOnly) {
        for (int i = 0; i < 36; i++) {
            ItemStack st = client.player.getInventory().getStack(i);
            if (st.isOf(Items.TOTEM_OF_UNDYING) && (!plainOnly || !st.hasGlint())) return i;
        }
        return -1;
    }

    private static void swapToOffhand(MinecraftClient client, int invSlot) {
        int syncId = client.player.playerScreenHandler.syncId;
        int screenSlot = invSlot < 9 ? invSlot + 36 : invSlot;
        client.interactionManager.clickSlot(syncId, screenSlot, 40, SlotActionType.SWAP, client.player);
    }

}
