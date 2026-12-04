package dev.aicorp.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class PartItem extends Item {
    public enum Kind { CHASSIS, CPU, GPU, RAM, SSD, PSU }

    public final Kind kind;
    public final float tflops;
    public final int vram, ram, power, psu;

    public PartItem(Kind kind, float tflops, int vram, int ram, int power, int psu) {
        super(new Properties().stacksTo(16));
        this.kind = kind;
        this.tflops = tflops;
        this.vram = vram;
        this.ram = ram;
        this.power = power;
        this.psu = psu;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("aicorp.part." + kind.name().toLowerCase()).withStyle(ChatFormatting.DARK_AQUA));
        if (tflops > 0) tip.add(Component.literal(tflops + " TFLOPS").withStyle(ChatFormatting.GRAY));
        if (vram > 0) tip.add(Component.literal(vram + " GB VRAM").withStyle(ChatFormatting.GRAY));
        if (ram > 0) tip.add(Component.literal(ram + " GB RAM").withStyle(ChatFormatting.GRAY));
        if (power > 0) tip.add(Component.literal(power + " FE/t").withStyle(ChatFormatting.RED));
        if (psu > 0) tip.add(Component.literal("max " + psu + " FE/t").withStyle(ChatFormatting.GOLD));
    }
}
