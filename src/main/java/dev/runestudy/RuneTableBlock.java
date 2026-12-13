package dev.runestudy;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Пустой рукой: поднять уровень магии за опыт.
 * Руна в каждой руке и бумага в инвентаре: попытка открыть заклинание.
 */
public class RuneTableBlock extends Block {
    private static final int MAX_LEVEL = 5;

    public RuneTableBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected ItemActionResult onUseWithItem(ItemStack stack, BlockState blockState, World world, BlockPos pos,
                                             PlayerEntity player, Hand hand, BlockHitResult hit) {
        int first = RuneStudy.runeIndex(stack.getItem());
        if (hand != Hand.MAIN_HAND || first < 0) {
            return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(world instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity)) {
            return ItemActionResult.SUCCESS;
        }

        MagicState state = MagicState.get(serverWorld.getServer());
        MagicState.Mage mage = state.mage(player.getUuid());
        ItemStack other = player.getOffHandStack();
        int second = RuneStudy.runeIndex(other.getItem());
        int paper = player.getInventory().getSlotWithStack(new ItemStack(Items.PAPER));

        if (mage.level == 0) {
            say(player, Text.translatable("message.runestudy.locked"));
        } else if (second < 0) {
            say(player, Text.translatable("message.runestudy.need_second_rune"));
        } else if (paper < 0) {
            say(player, Text.translatable("message.runestudy.need_paper"));
        } else {
            Spell spell = Spell.fromRunes(serverWorld.getSeed(), player.getUuid(), first, second);
            if (spell != null && mage.knows(spell)) {
                // Уже известное сочетание: ничего не тратим.
                say(player, Text.translatable("message.runestudy.already", spell.title()));
                return ItemActionResult.SUCCESS;
            }
            player.getInventory().removeStack(paper, 1);
            stack.decrement(1);
            other.decrement(1);
            if (spell == null) {
                say(player, Text.translatable("message.runestudy.nothing"));
            } else {
                mage.known |= 1 << spell.ordinal();
                mage.selected = spell.ordinal();
                state.markDirty();
                say(player, Text.translatable("message.runestudy.learned", spell.title()));
            }
        }
        return ItemActionResult.SUCCESS;
    }

    @Override
    protected ActionResult onUse(BlockState blockState, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!(world instanceof ServerWorld serverWorld)) return ActionResult.SUCCESS;

        MagicState state = MagicState.get(serverWorld.getServer());
        MagicState.Mage mage = state.mage(player.getUuid());
        int price = mage.level + 1;

        if (mage.level >= MAX_LEVEL) {
            say(player, Text.translatable("message.runestudy.max_level"));
        } else if (player.experienceLevel < price) {
            say(player, Text.translatable("message.runestudy.need_xp", price));
        } else {
            player.addExperienceLevels(-price);
            mage.level++;
            mage.mana = mage.maxMana();
            state.markDirty();
            say(player, Text.translatable("message.runestudy.level_up", mage.level));
        }
        return ActionResult.SUCCESS;
    }

    private static void say(PlayerEntity player, Text text) {
        player.sendMessage(text, true);
    }
}
