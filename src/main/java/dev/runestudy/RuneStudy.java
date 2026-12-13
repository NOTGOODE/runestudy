package dev.runestudy;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class RuneStudy implements ModInitializer {
    public static final String ID = "runestudy";

    public static final Item EMBER_RUNE = item("ember_rune", new Item(new Item.Settings()));
    public static final Item FROST_RUNE = item("frost_rune", new Item(new Item.Settings()));
    public static final Item GALE_RUNE = item("gale_rune", new Item(new Item.Settings()));
    public static final Item LIFE_RUNE = item("life_rune", new Item(new Item.Settings()));
    public static final Item EARTH_RUNE = item("earth_rune", new Item(new Item.Settings()));
    public static final Item SHADOW_RUNE = item("shadow_rune", new Item(new Item.Settings()));
    public static final Item SPELLBOOK = item("spellbook", new SpellbookItem(new Item.Settings().maxCount(1)));

    public static final Block TABLE = Registry.register(Registries.BLOCK, Identifier.of(ID, "rune_table"),
            new RuneTableBlock(AbstractBlock.Settings.copy(Blocks.CRAFTING_TABLE)));
    public static final Item TABLE_ITEM = item("rune_table", new BlockItem(TABLE, new Item.Settings()));

    public static final Block GREAT_TABLE = Registry.register(Registries.BLOCK, Identifier.of(ID, "great_table"),
            new GreatTableBlock(AbstractBlock.Settings.copy(Blocks.CRAFTING_TABLE)));
    public static final Item GREAT_TABLE_ITEM = item("great_table", new BlockItem(GREAT_TABLE, new Item.Settings()));

    public static Item rune(int index) {
        return new Item[]{EMBER_RUNE, FROST_RUNE, GALE_RUNE, LIFE_RUNE, EARTH_RUNE, SHADOW_RUNE}[index];
    }

    private static Item item(String name, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(ID, name), item);
    }

    /** Порядковый номер руны или -1, если предмет не руна. */
    public static int runeIndex(Item item) {
        if (item == EMBER_RUNE) return 0;
        if (item == FROST_RUNE) return 1;
        if (item == GALE_RUNE) return 2;
        if (item == LIFE_RUNE) return 3;
        if (item == EARTH_RUNE) return 4;
        if (item == SHADOW_RUNE) return 5;
        return -1;
    }

    @Override
    public void onInitialize() {
        // Отдельная вкладка мода в творческом инвентаре.
        Registry.register(Registries.ITEM_GROUP, Identifier.of(ID, "main"), FabricItemGroup.builder()
                .icon(() -> new ItemStack(SPELLBOOK))
                .displayName(Text.translatable("itemGroup.runestudy"))
                .entries((context, entries) -> {
                    entries.add(TABLE_ITEM);
                    entries.add(GREAT_TABLE_ITEM);
                    entries.add(SPELLBOOK);
                    entries.add(EMBER_RUNE);
                    entries.add(FROST_RUNE);
                    entries.add(GALE_RUNE);
                    entries.add(LIFE_RUNE);
                    entries.add(EARTH_RUNE);
                    entries.add(SHADOW_RUNE);
                })
                .build());

        // Раз в секунду восстанавливаем ману тем, кто уже открыл магию.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 != 0) return;
            MagicState state = MagicState.get(server);
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                MagicState.Mage mage = state.mage(player.getUuid());
                if (mage.level > 0 && mage.mana < mage.maxMana()) {
                    mage.mana = Math.min(mage.maxMana(), mage.mana + 1 + mage.level);
                    state.markDirty();
                }
            }
        });
    }
}
