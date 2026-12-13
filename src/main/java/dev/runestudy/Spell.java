package dev.runestudy;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public enum Spell {
    // Новые заклинания добавляются только в конец: номера сохраняются в мире.
    SPARK("spark", 10),
    CHILL("chill", 15),
    LEAP("leap", 15),
    MEND("mend", 25),
    SIGHT("sight", 20),
    BOLT("bolt", 30),
    BLINK("blink", 20),
    SHIELD("shield", 25),
    HASTE("haste", 20),
    SWIFT("swift", 15),
    QUAKE("quake", 25),
    DRAIN("drain", 20),
    // Три разные руны
    METEOR("meteor", 40), STORM("storm", 45), BLIZZARD("blizzard", 40), REGEN("regen", 35),
    FIREWARD("fireward", 25), REPEL("repel", 25), MIGHT("might", 30), TIDE("tide", 20),
    // Четыре разные руны
    CATACLYSM("cataclysm", 60), SANCTUARY("sanctuary", 60), STILLNESS("stillness", 50), ASCEND("ascend", 40);

    public static final int RUNES = 6;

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
        for (int a = 0; a < RUNES; a++) {
            for (int b = a; b < RUNES; b++) pairs.add(a * RUNES + b);
        }
        Collections.shuffle(pairs, new Random(worldSeed ^ player.getMostSignificantBits() ^ player.getLeastSignificantBits()));
        int index = pairs.indexOf(Math.min(first, second) * RUNES + Math.max(first, second));
        return index >= 0 && index < METEOR.ordinal() ? values()[index] : null;
    }

    /** То же для великого стола: circle содержит по биту на каждую из 3 или 4 разных рун. */
    public static Spell fromCircle(long worldSeed, UUID player, int circle) {
        int size = Integer.bitCount(circle);
        List<Integer> circles = new ArrayList<>();
        for (int mask = 0; mask < (1 << RUNES); mask++) {
            if (Integer.bitCount(mask) == size) circles.add(mask);
        }
        Collections.shuffle(circles, new Random(worldSeed ^ player.getMostSignificantBits() ^ player.getLeastSignificantBits() ^ size));
        Spell first = size == 3 ? METEOR : CATACLYSM;
        int count = size == 3 ? 8 : 4;
        int index = circles.indexOf(circle);
        return index >= 0 && index < count ? values()[first.ordinal() + index] : null;
    }

    private static List<HostileEntity> enemies(ServerWorld world, ServerPlayerEntity player, double radius) {
        return world.getEntitiesByClass(HostileEntity.class, player.getBoundingBox().expand(radius), HostileEntity::isAlive);
    }

    private static void hurt(ServerPlayerEntity player, HostileEntity mob, float amount) {
        mob.damage(player.getDamageSources().indirectMagic(player, player), amount);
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
                for (HostileEntity mob : enemies(world, player, 3 + power * 2)) {
                    hurt(player, mob, 2.0f * power);
                    mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60 * power, power));
                }
            }
            case LEAP -> {
                for (HostileEntity mob : enemies(world, player, 3)) {
                    hurt(player, mob, 1.0f + power);
                }
                double force = 0.4 * power;
                player.addVelocity(look.x * force, 0.3 + 0.2 * power, look.z * force);
                player.velocityModified = true;
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 40 + 20 * power));
            }
            case MEND -> player.heal(3.0f * power);
            case SIGHT -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600 * power));
            case BOLT -> {
                HitResult hit = player.raycast(16 * power, 1.0f, false);
                LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(world);
                if (hit.getType() != HitResult.Type.MISS && lightning != null) {
                    lightning.refreshPositionAfterTeleport(hit.getPos());
                    world.spawnEntity(lightning);
                }
            }
            case BLINK -> {
                // Дальше стены не переносит; ищем самое дальнее свободное место.
                double reach = player.raycast(4 + power * 3, 1.0f, false).getPos().distanceTo(player.getEyePos());
                for (double distance = reach; distance >= 1; distance -= 0.5) {
                    Vec3d step = look.multiply(distance);
                    if (world.isSpaceEmpty(player, player.getBoundingBox().offset(step))) {
                        player.requestTeleport(player.getX() + step.x, player.getY() + step.y, player.getZ() + step.z);
                        player.fallDistance = 0;
                        break;
                    }
                }
            }
            case SHIELD -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 300 * power, power - 1));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 100 * power, 0));
            }
            case HASTE -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 600 * power, power - 1));
            case SWIFT -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 400 * power, power - 1));
            case QUAKE -> {
                for (HostileEntity mob : enemies(world, player, 2 + power)) {
                    hurt(player, mob, 2.0f + power);
                    mob.addVelocity(0, 0.25 + 0.15 * power, 0);
                    mob.velocityModified = true;
                }
            }
            case DRAIN -> enemies(world, player, 4 + power * 2).stream()
                    .min(Comparator.comparingDouble(player::squaredDistanceTo))
                    .ifPresent(mob -> {
                        hurt(player, mob, 3.0f * power);
                        player.heal(1.5f * power);
                    });
            case METEOR -> {
                HitResult hit = player.raycast(48, 1.0f, false);
                if (hit.getType() != HitResult.Type.MISS) {
                    Vec3d at = hit.getPos();
                    // Блоки не ломает, самого заклинателя не задевает.
                    world.createExplosion(player, at.x, at.y, at.z, 2.0f + power, World.ExplosionSourceType.NONE);
                }
            }
            case STORM -> enemies(world, player, 6 + power * 3).stream().limit(2L * power).forEach(mob -> {
                LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(world);
                if (lightning != null) {
                    lightning.refreshPositionAfterTeleport(mob.getPos());
                    world.spawnEntity(lightning);
                }
            });
            case BLIZZARD -> {
                for (HostileEntity mob : enemies(world, player, 6 + power * 2)) {
                    hurt(player, mob, 3.0f + 2 * power);
                    mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100 * power, 3));
                    mob.setFrozenTicks(200 + 100 * power);
                }
            }
            case REGEN -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200 * power, 1));
            case FIREWARD -> {
                player.extinguish();
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 1200 * power));
            }
            case REPEL -> {
                for (HostileEntity mob : enemies(world, player, 4 + power)) {
                    mob.takeKnockback(0.8 * power, player.getX() - mob.getX(), player.getZ() - mob.getZ());
                    mob.velocityModified = true;
                }
            }
            case MIGHT -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 400 * power, power - 1));
            case TIDE -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING, 1200 * power));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.DOLPHINS_GRACE, 600 * power));
            }
            case CATACLYSM -> {
                for (HostileEntity mob : enemies(world, player, 8 + power * 2)) {
                    hurt(player, mob, 8.0f + 4 * power);
                    mob.setOnFireFor(3 * power);
                }
            }
            case SANCTUARY -> {
                player.heal(player.getMaxHealth());
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 600 * power, 3));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 200 * power, 1));
            }
            case STILLNESS -> {
                for (HostileEntity mob : enemies(world, player, 8 + power * 2)) {
                    mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100 * power, 9));
                    mob.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 100 * power, 3));
                }
            }
            case ASCEND -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 30 * power, 3));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 300 * power));
            }
        }
    }
}
