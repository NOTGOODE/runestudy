package dev.runestudy;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Клик руной: добавить её в круг (или убрать). Клик бумагой: объединить.
 * Клик пустой рукой: очистить круг. Руны тратятся только при объединении.
 */
public class GreatTableBlock extends Block {
    public GreatTableBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected ItemActionResult onUseWithItem(ItemStack stack, BlockState blockState, World world, BlockPos pos,
                                             PlayerEntity player, Hand hand, BlockHitResult hit) {
        int rune = RuneStudy.runeIndex(stack.getItem());
        boolean paper = stack.isOf(Items.PAPER);
        if (hand != Hand.MAIN_HAND || (rune < 0 && !paper)) {
            return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(world instanceof ServerWorld serverWorld)) return ItemActionResult.SUCCESS;

        MagicState state = MagicState.get(serverWorld.getServer());
        MagicState.Mage mage = state.mage(player.getUuid());

        if (rune >= 0) {
            int next = mage.pending ^ (1 << rune);
            if (Integer.bitCount(next) > 4) {
                say(player, Text.translatable("message.runestudy.circle_full"));
            } else {
                mage.pending = next;
                say(player, circle(next));
            }
            return ItemActionResult.SUCCESS;
        }

        int count = Integer.bitCount(mage.pending);
        int needed = count == 4 ? 5 : 3;
        if (count < 3) {
            say(player, Text.translatable("message.runestudy.need_three"));
            return ItemActionResult.SUCCESS;
        }
        if (mage.level < needed) {
            say(player, Text.translatable("message.runestudy.need_level", needed));
            return ItemActionResult.SUCCESS;
        }
        for (int i = 0; i < Spell.RUNES; i++) {
            if ((mage.pending & (1 << i)) != 0 && slotOf(player, i) < 0) {
                say(player, Text.translatable("message.runestudy.missing_rune", new ItemStack(RuneStudy.rune(i)).getName()));
                return ItemActionResult.SUCCESS;
            }
        }

        Spell spell = Spell.fromCircle(serverWorld.getSeed(), player.getUuid(), mage.pending);
        if (spell != null && mage.knows(spell)) {
            say(player, Text.translatable("message.runestudy.already", spell.title()));
            mage.pending = 0;
            return ItemActionResult.SUCCESS;
        }
        for (int i = 0; i < Spell.RUNES; i++) {
            if ((mage.pending & (1 << i)) != 0) player.getInventory().removeStack(slotOf(player, i), 1);
        }
        stack.decrement(1);
        mage.pending = 0;
        if (spell == null) {
            say(player, Text.translatable("message.runestudy.nothing"));
        } else {
            mage.known |= 1 << spell.ordinal();
            mage.selected = spell.ordinal();
            state.markDirty();
            say(player, Text.translatable("message.runestudy.learned", spell.title()));
        }
        return ItemActionResult.SUCCESS;
    }

    @Override
    protected ActionResult onUse(BlockState blockState, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!(world instanceof ServerWorld serverWorld)) return ActionResult.SUCCESS;
        MagicState.get(serverWorld.getServer()).mage(player.getUuid()).pending = 0;
        say(player, Text.translatable("message.runestudy.circle_cleared"));
        return ActionResult.SUCCESS;
    }

    private static int slotOf(PlayerEntity player, int rune) {
        return player.getInventory().getSlotWithStack(new ItemStack(RuneStudy.rune(rune)));
    }

    private static Text circle(int runes) {
        MutableText text = Text.translatable("message.runestudy.circle");
        for (int i = 0; i < Spell.RUNES; i++) {
            if ((runes & (1 << i)) != 0) text.append(" [").append(new ItemStack(RuneStudy.rune(i)).getName()).append("]");
        }
        return text;
    }

    private static void say(PlayerEntity player, Text text) {
        player.sendMessage(text, true);
    }
}
