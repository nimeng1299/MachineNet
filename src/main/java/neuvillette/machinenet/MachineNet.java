package neuvillette.machinenet;

import com.mojang.logging.LogUtils;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import neuvillette.machinenet.block.NetworkCableBlock;
import neuvillette.machinenet.block.NetworkDeviceBlockEntity;
import neuvillette.machinenet.block.NetworkSwitchBlock;
import neuvillette.machinenet.network.CableNetworks;
import neuvillette.machinenet.network.SwitchRegistry;

@Mod(MachineNet.MOD_ID)
public final class MachineNet {
    public static final String MOD_ID = "machinenet";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);

    public static final Supplier<AttachmentType<SwitchRegistry>> SWITCHES = ATTACHMENTS.register(
            "switches", () -> AttachmentType.builder(SwitchRegistry::new).build());
    public static final Supplier<AttachmentType<CableNetworks>> NETWORKS = ATTACHMENTS.register(
            "networks", () -> AttachmentType.builder(holder ->
                    holder instanceof ServerLevel level ? new CableNetworks(level) : new CableNetworks()).build());

    public static final DeferredBlock<NetworkCableBlock> NETWORK_CABLE = BLOCKS.registerBlock(
            "network_cable", NetworkCableBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5F).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<NetworkSwitchBlock> NETWORK_SWITCH = BLOCKS.registerBlock(
            "network_switch", NetworkSwitchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.5F).sound(SoundType.METAL).noOcclusion());
    public static final Supplier<BlockEntityType<NetworkDeviceBlockEntity>> NETWORK_DEVICE = BLOCK_ENTITY_TYPES.register(
            "network_device", () -> BlockEntityType.Builder.of(NetworkDeviceBlockEntity::new, NETWORK_SWITCH.get()).build(null));

    public MachineNet(IEventBus modBus) {
        ITEMS.registerSimpleBlockItem(NETWORK_CABLE);
        ITEMS.registerSimpleBlockItem(NETWORK_SWITCH);
        CREATIVE_TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.machinenet.main"))
                .icon(NETWORK_CABLE::toStack)
                .displayItems((parameters, output) -> {
                    output.accept(NETWORK_CABLE.get());
                    output.accept(NETWORK_SWITCH.get());
                })
                .build());

        BLOCKS.register(modBus);
        BLOCK_ENTITY_TYPES.register(modBus);
        ITEMS.register(modBus);
        CREATIVE_TABS.register(modBus);
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(CableNetworks::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(CableNetworks::onChunkUnload);
        LogUtils.getLogger().info("MachineNet loaded");
    }
}
