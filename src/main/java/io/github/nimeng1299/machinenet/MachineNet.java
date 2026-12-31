package io.github.nimeng1299.machinenet;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;

@Mod(MachineNet.MOD_ID)
public final class MachineNet {
    public static final String MOD_ID = "machinenet";

    public MachineNet() {
        LogUtils.getLogger().info("MachineNet loaded");
    }
}
