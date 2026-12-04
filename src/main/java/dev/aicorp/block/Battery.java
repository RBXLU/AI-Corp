package dev.aicorp.block;

import net.neoforged.neoforge.energy.EnergyStorage;

public class Battery extends EnergyStorage {
    public Battery(int cap, int in, int out) { super(cap, in, out); }

    public void set(int v) { energy = Math.max(0, Math.min(capacity, v)); }
}
