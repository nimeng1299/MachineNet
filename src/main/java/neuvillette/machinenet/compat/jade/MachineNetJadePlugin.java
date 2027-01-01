package neuvillette.machinenet.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.block.NetworkCableBlock;
import neuvillette.machinenet.block.NetworkDeviceBlock;
import neuvillette.machinenet.block.NetworkDeviceBlockEntity;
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
        registration.registerBlockDataProvider(IpAddressProvider.INSTANCE, NetworkDeviceBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(NetworkIdProvider.INSTANCE, NetworkCableBlock.class);
        registration.registerBlockComponent(NetworkIdProvider.INSTANCE, NetworkDeviceBlock.class);
        registration.registerBlockComponent(IpAddressProvider.INSTANCE, NetworkDeviceBlock.class);
    }

    private enum NetworkIdProvider implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(MachineNet.MOD_ID, "network_id");
        private static final String ID = "machinenet:network_id";

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getLevel() instanceof ServerLevel level && accessor.getBlock() instanceof NetworkNode node) {
                data.putLong(ID, node.getNetworkId(level, accessor.getPosition()));
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(ID)) {
                return;
            }
            long id = data.getLong(ID);
            Component value = id == 0
                    ? Component.translatable("tooltip.machinenet.disconnected")
                    : Component.literal(Long.toString(id));
            tooltip.add(Component.translatable("tooltip.machinenet.network_id", value));
        }
    }

    private enum IpAddressProvider implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(MachineNet.MOD_ID, "ip_address");
        private static final String IP_ADDRESS = UID.toString();

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            String ip = accessor.getBlockEntity() instanceof NetworkDeviceBlockEntity device ? device.getIpAddress() : null;
            data.putString(IP_ADDRESS, ip == null ? "" : ip);
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(IP_ADDRESS)) {
                return;
            }
            String ip = data.getString(IP_ADDRESS);
            Component value = ip.isBlank()
                    ? Component.translatable("tooltip.machinenet.unassigned")
                    : Component.literal(ip);
            tooltip.add(Component.translatable("tooltip.machinenet.ip_address", value));
        }
    }
}
