package dev.runestudy;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * ПКМ: применить заклинание. Shift + ПКМ: выбрать следующее.
 * Перо в другой руке ослабляет, огненный порошок усиливает (с 3 уровня).
 */
public class SpellbookItem extends Item {
    public SpellbookItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!(world instanceof ServerWorld serverWorld) || !(user instanceof ServerPlayerEntity player)) {
            return TypedActionResult.success(stack);
        }

        MagicState state = MagicState.get(serverWorld.getServer());
        MagicState.Mage mage = state.mage(player.getUuid());
        if (mage.known == 0) {
            say(player, Text.translatable("message.runestudy.empty_book"));
            return TypedActionResult.fail(stack);
        }

        Spell[] spells = Spell.values();
        if (player.isSneaking()) {
            do {
                mage.selected = (mage.selected + 1) % spells.length;
            } while (!mage.knows(spells[mage.selected]));
            state.markDirty();
            say(player, Text.translatable("message.runestudy.selected",
                    spells[mage.selected].title(), mage.mana, mage.maxMana()));
            return TypedActionResult.success(stack);
        }

        Spell spell = spells[mage.selected];
        ItemStack focus = player.getStackInHand(hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND);
        int power = focus.isOf(Items.FEATHER) ? 1 : focus.isOf(Items.BLAZE_POWDER) ? 3 : 2;
        if (power == 3 && mage.level < 3) {
            say(player, Text.translatable("message.runestudy.too_weak"));
            return TypedActionResult.fail(stack);
        }

        int cost = spell.cost * power / 2;
        if (mage.mana < cost) {
            say(player, Text.translatable("message.runestudy.no_mana", mage.mana, cost));
            return TypedActionResult.fail(stack);
        }

        mage.mana -= cost;
        state.markDirty();
        spell.cast(serverWorld, player, power);
        player.getItemCooldownManager().set(this, 20);
        say(player, Text.translatable("message.runestudy.selected", spell.title(), mage.mana, mage.maxMana()));
        return TypedActionResult.success(stack);
    }

    private static void say(PlayerEntity player, Text text) {
        player.sendMessage(text, true);
    }
}
