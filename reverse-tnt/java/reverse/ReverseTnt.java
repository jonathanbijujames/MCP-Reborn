package reverse;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.references.BlockItemId;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import reverse.mixin.FireAccess;

public class ReverseTnt implements ModInitializer {
    private static final Identifier NAME = Identifier.fromNamespaceAndPath("reverse_tnt", "reverse_tnt");
    private static final BlockItemId ID = BlockItemId.create(NAME, NAME);
    public static final TntBlock BLOCK = new TntBlock(BlockBehaviour.Properties.of().setId(ID.block())
        .mapColor(MapColor.COLOR_PURPLE).instabreak().sound(BlockSoundSets.GRASS).ignitedByLava()
        .isRedstoneConductor((state, level, pos) -> false).lightLevel(state -> 7));

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.BLOCK, ID.block(), BLOCK);
        ((FireAccess) Blocks.FIRE).invokeSetFlammable(BLOCK, 15, 100);
        BlockItem item = new BlockItem(BLOCK, new Item.Properties().setId(ID.item())
            .useBlockDescriptionPrefix().dispensed(DispenseBehaviorIds.TNT));
        Registry.register(BuiltInRegistries.ITEM, ID.item(), item);
        item.registerBlocks(Item.BY_BLOCK, item);
        for (String tab : new String[]{"redstone_blocks", "combat"}) {
            CreativeModeTabEvents.modifyOutputEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB,
                Identifier.withDefaultNamespace(tab))).register(output -> output.insertAfter(Items.TNT, item));
        }
    }

    public static PrimedTnt arm(PrimedTnt tnt) {
        tnt.setBlockState(BLOCK.defaultBlockState());
        tnt.setFuse(Vortex.DURATION);
        tnt.setDeltaMovement(0, 0, 0);
        return tnt;
    }
}
