package dev.runestudy;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Уровень, мана и выученные заклинания каждого игрока. Сохраняется вместе с миром. */
public class MagicState extends PersistentState {
    public static class Mage {
        public int level;
        public int mana;
        public int known;    // битовая маска выученных заклинаний
        public int selected; // номер выбранного заклинания
        public int pending;  // руны в круге великого стола, не сохраняется

        public int maxMana() {
            return 40 + level * 20;
        }

        public boolean knows(Spell spell) {
            return (known & (1 << spell.ordinal())) != 0;
        }
    }

    private static final PersistentState.Type<MagicState> TYPE =
            new PersistentState.Type<>(MagicState::new, MagicState::fromNbt, null);

    private final Map<UUID, Mage> mages = new HashMap<>();

    public static MagicState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, RuneStudy.ID);
    }

    public Mage mage(UUID id) {
        return mages.computeIfAbsent(id, key -> new Mage());
    }

    private static MagicState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        MagicState state = new MagicState();
        for (String key : nbt.getKeys()) {
            NbtCompound tag = nbt.getCompound(key);
            Mage mage = state.mage(UUID.fromString(key));
            mage.level = tag.getInt("level");
            mage.mana = tag.getInt("mana");
            mage.known = tag.getInt("known");
            mage.selected = tag.getInt("selected");
        }
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        mages.forEach((id, mage) -> {
            NbtCompound tag = new NbtCompound();
            tag.putInt("level", mage.level);
            tag.putInt("mana", mage.mana);
            tag.putInt("known", mage.known);
            tag.putInt("selected", mage.selected);
            nbt.put(id.toString(), tag);
        });
        return nbt;
    }
}
