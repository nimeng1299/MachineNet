package neuvillette.machinenet.compat.jade;

import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.block.NetworkCableBlock;
import neuvillette.machinenet.block.NetworkDeviceBlock;
import neuvillette.machinenet.block.NetworkDeviceBlockEntity;
import neuvillette.machinenet.block.NetworkSwitchBlock;
import neuvillette.machinenet.network.NetworkNode;
import neuvillette.machinenet.network.SwitchRegistry;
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
        private static final String SWITCH_CONFLICT = "machinenet:switch_conflict";

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getLevel() instanceof ServerLevel level && accessor.getBlock() instanceof NetworkNode node) {
                long id = node.getNetworkId(level, accessor.getPosition());
                data.putLong(ID, id);
                if (node instanceof NetworkSwitchBlock) {
                    GlobalPos registered = SwitchRegistry.get(level.getServer()).getSwitchPosition(level.dimension(), id);
                    data.putBoolean(SWITCH_CONFLICT, registered != null && !registered.pos().equals(accessor.getPosition()));
                }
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
            if (data.getBoolean(SWITCH_CONFLICT)) {
                tooltip.add(Component.translatable("tooltip.machinenet.switch_conflict").withStyle(ChatFormatting.RED));
            }
        }
    }

    private enum IpAddressProvider implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(MachineNet.MOD_ID, "ip_address");
        private static final String PUBLIC_IP_ADDRESS = "machinenet:public_ip_address";
        private static final String LAN_IP_ADDRESS = "machinenet:lan_ip_address";

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof NetworkDeviceBlockEntity device) {
                data.putString(PUBLIC_IP_ADDRESS, Objects.toString(device.getPublicIpAddress(), ""));
                data.putString(LAN_IP_ADDRESS, Objects.toString(device.getLanIpAddress(), ""));
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            appendAddress(tooltip, data, PUBLIC_IP_ADDRESS, "tooltip.machinenet.public_ip_address");
            appendAddress(tooltip, data, LAN_IP_ADDRESS, "tooltip.machinenet.lan_ip_address");
        }

        private static void appendAddress(ITooltip tooltip, CompoundTag data, String key, String translationKey) {
            if (!data.contains(key)) {
                return;
            }
            String ip = data.getString(key);
            Component value = ip.isBlank()
                    ? Component.translatable("tooltip.machinenet.unassigned")
                    : Component.literal(ip);
            tooltip.add(Component.translatable(translationKey, value));
        }
    }
}
