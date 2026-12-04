package dev.aicorp.item;

import dev.aicorp.Reg;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class BladeItem extends Item {
    public BladeItem() { super(new Properties().stacksTo(1)); }

    public static BladeStats stats(ItemStack s) { return s.get(Reg.BLADE_STATS.get()); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        var st = stats(stack);
        if (st == null) return;
        tip.add(Component.literal(String.format("%.0f TFLOPS  |  %d GB VRAM  |  %d GB RAM", st.tflops(), st.vram(), st.ram())).withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal(st.power() + " FE/t @100%").withStyle(ChatFormatting.RED));
    }
}
