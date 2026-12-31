package neuvillette.machinenet.compat.jade;

import java.util.Arrays;
import java.util.stream.Collectors;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.block.NetworkCableBlock;
import neuvillette.machinenet.block.NetworkDeviceBlock;
import neuvillette.machinenet.network.NetworkNode;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class MachineNetJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(NetworkIdProvider.INSTANCE, NetworkCableBlock.class);
        registration.registerBlockDataProvider(NetworkIdProvider.INSTANCE, NetworkDeviceBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(NetworkIdProvider.INSTANCE, NetworkCableBlock.class);
        registration.registerBlockComponent(NetworkIdProvider.INSTANCE, NetworkDeviceBlock.class);
    }

    private enum NetworkIdProvider implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(MachineNet.MOD_ID, "network_id");
        private static final String IDS = "machinenet:network_ids";

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getLevel() instanceof ServerLevel level && accessor.getBlock() instanceof NetworkNode node) {
                data.putLongArray(IDS, node.getNetworkIds(level, accessor.getPosition(), accessor.getBlockState()));
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(IDS)) {
                return;
            }
            long[] ids = data.getLongArray(IDS);
            Component value = ids.length == 0
                    ? Component.translatable("tooltip.machinenet.disconnected")
                    : Component.literal(Arrays.stream(ids).mapToObj(Long::toString).collect(Collectors.joining(", ")));
            tooltip.add(Component.translatable("tooltip.machinenet.network_id", value));
        }
    }
}
