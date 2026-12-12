package dev.skyminer;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.LootTables;
import net.minecraft.loot.condition.RandomChanceLootCondition;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.provider.number.ConstantLootNumberProvider;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import com.mojang.serialization.MapCodec;
import java.util.List;

public final class SkyMiner implements ModInitializer {
    public static final String ID = "skyminer";
    public static final Item TEMPLATE = registerItem("bedrock_upgrade_smithing_template",
            new Item(new Item.Settings()));
    public static final Item ENHANCED_DIAMOND = registerItem("bedrock_enhanced_diamond_pickaxe",
            new MiningPickaxe(ToolMaterials.DIAMOND, false, false));
    public static final Item ENHANCED_NETHERITE = registerItem("bedrock_enhanced_netherite_pickaxe",
            new MiningPickaxe(ToolMaterials.NETHERITE, true, false));
    public static final Item BEDROCK_PICKAXE = registerItem("bedrock_pickaxe",
            new MiningPickaxe(ToolMaterials.NETHERITE, true, true));
    public static final Item SKY_CANDY = registerItem("sky_candy",
            new Item(new Item.Settings()
                    .food(new FoodComponent.Builder()
                            .nutrition(4)
                            .saturationModifier(0.3F)
                            .statusEffect(new StatusEffectInstance(StatusEffects.HUNGER, 5 * 20), 1.0F)
                            .build())
                    .component(DataComponentTypes.LORE,
                            new LoreComponent(List.of(Text.translatable("tooltip.skyminer.sky_candy"))))));

    public static final Block SKY_BLOCK = registerBlock("sky_block");
    public static final Block VOID_BLOCK = registerBlock("void_block");
    public static final BlockEntityType<BoundaryBlockEntity> BOUNDARY_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, id("boundary"),
            BlockEntityType.Builder.create(BoundaryBlockEntity::new, SKY_BLOCK, VOID_BLOCK).build(null));

    @Override
    public void onInitialize() {
        MiningPackets.register();
        ServerPlayNetworking.registerGlobalReceiver(MiningPackets.Input.ID,
                (packet, context) -> ServerMining.input(context.player(), packet));
        ServerPlayNetworking.registerGlobalReceiver(MiningPackets.Probe.ID,
                (packet, context) -> ServerMining.probe(context.player(), packet));
        ServerTickEvents.END_SERVER_TICK.register(ServerMining::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ServerMining.remove(handler.player));

        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (source.isBuiltin() && LootTables.END_CITY_TREASURE_CHEST.equals(key)) {
                table.pool(LootPool.builder()
                        .rolls(ConstantLootNumberProvider.create(1))
                        .conditionally(RandomChanceLootCondition.builder(0.10F))
                        .with(ItemEntry.builder(TEMPLATE)));
            }
        });

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> entries.add(TEMPLATE));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(entries -> entries.add(SKY_CANDY));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            entries.add(ENHANCED_DIAMOND);
            entries.add(ENHANCED_NETHERITE);
            entries.add(BEDROCK_PICKAXE);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.BUILDING_BLOCKS).register(entries -> {
            entries.add(SKY_BLOCK);
            entries.add(VOID_BLOCK);
        });
    }

    public static Identifier id(String path) {
        return Identifier.of(ID, path);
    }

    static boolean canMineBedrock(ItemStack stack) {
        return stack.isOf(ENHANCED_DIAMOND) || stack.isOf(ENHANCED_NETHERITE) || stack.isOf(BEDROCK_PICKAXE);
    }

    private static Item registerItem(String name, Item item) {
        return Registry.register(Registries.ITEM, id(name), item);
    }

    private static Block registerBlock(String name) {
        Block block = Registry.register(Registries.BLOCK, id(name),
                new BoundaryBlock(AbstractBlock.Settings.copy(Blocks.OBSIDIAN).strength(3, 6).nonOpaque()));
        registerItem(name, new BlockItem(block, new Item.Settings()));
        return block;
    }

    private static final class MiningPickaxe extends PickaxeItem {
        private final boolean boundaryMining;

        private MiningPickaxe(ToolMaterials material, boolean fireproof, boolean boundaryMining) {
            super(material, settings(material, fireproof));
            this.boundaryMining = boundaryMining;
        }

        private static Settings settings(ToolMaterials material, boolean fireproof) {
            Settings settings = new Settings().attributeModifiers(PickaxeItem.createAttributeModifiers(material, 1, -2.8F));
            return fireproof ? settings.fireproof() : settings;
        }

        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("tooltip.skyminer.bedrock").formatted(Formatting.GRAY));
            if (boundaryMining) {
                tooltip.add(Text.translatable("tooltip.skyminer.boundaries").formatted(Formatting.GRAY));
                tooltip.add(Text.translatable("tooltip.skyminer.magnet").formatted(Formatting.GRAY));
            }
        }
    }

    private static final class BoundaryBlock extends BlockWithEntity {
        private static final MapCodec<BoundaryBlock> CODEC = createCodec(BoundaryBlock::new);

        private BoundaryBlock(Settings settings) {
            super(settings);
        }

        @Override
        protected MapCodec<BoundaryBlock> getCodec() {
            return CODEC;
        }

        @Override
        protected BlockRenderType getRenderType(BlockState state) {
            return BlockRenderType.INVISIBLE;
        }

        @Override
        public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
            return new BoundaryBlockEntity(pos, state);
        }
    }

    public static final class BoundaryBlockEntity extends BlockEntity {
        public BoundaryBlockEntity(BlockPos pos, BlockState state) {
            super(BOUNDARY_ENTITY, pos, state);
        }
    }
}
