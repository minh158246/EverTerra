package myth.explore;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;
final class ExploreLoot {
    static boolean hasBosses(){return FabricLoader.getInstance().isModLoaded("everterra_bosses");}
    static ResourceKey<LootTable> key(String path){
        return ResourceKey.create(Registries.LOOT_TABLE,Identifier.fromNamespaceAndPath(hasBosses()?"everterra_next":"everterra_structures","chests/"+path));
    }
    static boolean assign(WorldGenLevel world,BlockPos pos,String path){
        if(!(world.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest))return false;
        if(chest.getLootTable()!=null)return true;
        chest.setLootTable(key(path));chest.setLootTableSeed(world.getSeed()^Mth.getSeed(pos.getX(),pos.getY(),pos.getZ())^path.hashCode());chest.setChanged();return true;
    }
    static BlockState altar(int kind){
        if(hasBosses()){
            var b=BuiltInRegistries.BLOCK.getValue(Identifier.parse("everterra_next:sanctuary_altar"));
            if(b!=Blocks.AIR){
                var state=b.defaultBlockState();
                if(b.getStateDefinition().getProperty("natural") instanceof BooleanProperty natural)state=state.setValue(natural,true);
                if(b.getStateDefinition().getProperty("island") instanceof IntegerProperty island)state=state.setValue(island,kind);
                return state;
            }
        }
        return Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
    }
}
