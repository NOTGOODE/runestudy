package dev.runestudy;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public enum Spell {
    SPARK("spark", 10),
    CHILL("chill", 15),
    LEAP("leap", 15),
    MEND("mend", 25),
    SIGHT("sight", 20);

    public final String id;
    public final int cost;

    Spell(String id, int cost) {
        this.id = id;
        this.cost = cost;
    }

    public Text title() {
        return Text.translatable("spell.runestudy." + id);
    }

    /**
     * Какое заклинание даёт пара рун. Рецепты свои для каждого мира и игрока,
     * порядок рук не важен. Возвращает null, если пара пустая.
     */
    public static Spell fromRunes(long worldSeed, UUID player, int first, int second) {
        List<Integer> pairs = new ArrayList<>();
        for (int a = 0; a < 4; a++) {
            for (int b = a; b < 4; b++) pairs.add(a * 4 + b);
        }
        Collections.shuffle(pairs, new Random(worldSeed ^ player.getMostSignificantBits() ^ player.getLeastSignificantBits()));
        int index = pairs.indexOf(Math.min(first, second) * 4 + Math.max(first, second));
        return index >= 0 && index < values().length ? values()[index] : null;
    }

    /** power: 1 — ослабленный, 2 — обычный, 3 — усиленный. */
    public void cast(ServerWorld world, ServerPlayerEntity player, int power) {
        Vec3d look = player.getRotationVector();
        switch (this) {
            case SPARK -> {
                for (int i = 0; i < power; i++) {
                    Vec3d direction = look.rotateY((i - (power - 1) / 2.0f) * 0.15f);
                    SmallFireballEntity ball = new SmallFireballEntity(world, player, direction);
                    ball.setPosition(player.getX() + look.x, player.getEyeY() - 0.1, player.getZ() + look.z);
                    world.spawnEntity(ball);
                }
            }
            case CHILL -> {
                for (HostileEntity mob : world.getEntitiesByClass(HostileEntity.class,
                        player.getBoundingBox().expand(3 + power * 2), HostileEntity::isAlive)) {
                    mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60 * power, power));
                }
            }
            case LEAP -> {
                double force = 0.4 * power;
                player.addVelocity(look.x * force, 0.3 + 0.2 * power, look.z * force);
                player.velocityModified = true;
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 40 + 20 * power));
            }
            case MEND -> player.heal(3.0f * power);
            case SIGHT -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600 * power));
        }
    }
}
