package com.mindcontroldog.ant;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.*;

/** The passage has a walkable chord at y=48 beneath a ribbed crystal vault. */
public final class Tunnel extends FlatLevelSource {
    public static final int FLOOR=48, HEART=200;
    private static final Block[] TISSUE={Blocks.NETHER_WART_BLOCK,Blocks.RED_MUSHROOM_BLOCK,Blocks.CRIMSON_HYPHAE,Blocks.SHROOMLIGHT};
    public static final Map<BlockPos,Block> CORE=heart();
    private static Map<BlockPos,Block> heart(){
        var map=new LinkedHashMap<BlockPos,Block>();
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int h=0;h<=4;h++){
            double shape=x*x*.78+z*z+(h-1.6)*(h-1.6)*1.22;
            if(shape>6.4 && !(h==4 && Math.abs(z)==1 && Math.abs(x)<2))continue;
            int mix=Math.floorMod(x*13+z*7+h*3,13);
            map.put(new BlockPos(HEART+x,FLOOR+h,z),TISSUE[mix<6?0:mix<9?1:mix<11?2:3]);
        }
        return Map.copyOf(map);
    }
    private static FlatLevelGeneratorSettings settings(RegistryAccess regs){
        var f=new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct(List.of())),regs.lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).getOrThrow(Biomes.THE_VOID),List.of());
        f.getLayersInfo().add(new FlatLayerInfo(128,Blocks.AMETHYST_BLOCK));f.updateLayers();
        return f;
    }
    private record Mound(int x,int z,double rx,double rz,double height){}
    private final List<Mound> mounds=new ArrayList<>();
    public Tunnel(RegistryAccess regs,UUID seed){
        super(settings(regs));
        Random r=new Random(seed.getLeastSignificantBits()^seed.getMostSignificantBits());
        int side=1;
        for(int x=18;x<186;x+=Math.max(7,23-x/11)){
            side=-side;
            for(int i=0;i<=x/70;i++){
                mounds.add(new Mound(x+r.nextInt(4),side*(i==0?2:7+r.nextInt(4)),4+r.nextInt(3),5+r.nextInt(4),3+x/44.0+r.nextInt(3)));
            }
        }
    }
    private int sand(int x,int z){
        int height=0;
        for(Mound m:mounds){
            double dx=(x-m.x)/m.rx,dz=(z-m.z)/m.rz;
            double v=1-dx*dx-dz*dz;
            if(v>0)height=Math.max(height,(int)Math.ceil(Math.sqrt(v)*m.height));
        }
        return height;
    }
    public Block material(int x,int y,int z,int pile){
        if(y==0||y==127)return Blocks.BEDROCK;
        boolean deep=x>=178+Math.round(3*Math.sin(z*.65)+2*Math.sin(y*.55));
        Block rock=deep?Blocks.REDSTONE_BLOCK:Blocks.AMETHYST_BLOCK;
        if(x<-12||x>221||y<47||y>84||Math.abs(z)>20)return rock;
        if(x>=197&&x<=203&&y>=48&&y<=52&&Math.abs(z)<=3){
            var b=CORE.get(new BlockPos(x,y,z));if(b!=null)return b;
        }
        int dz=Math.abs(z);
        if(x==-4&&dz<=4&&y>=47&&y<=54){
            if(dz==4||y==47||y==54)return (dz==4&&y%3==0)?Blocks.SEA_LANTERN:Blocks.CRYING_OBSIDIAN;
            return Blocks.AIR;
        }
        int end=Math.max(0,Math.max(5-x,x-203));
        int d2=z*z+(y-62)*(y-62)+end*end;
        int ring=Math.floorMod(x,10);
        int rad=ring==0?16:ring==1||ring==9?17:18;
        if(y==47&&dz<=7&&x>=-4&&x<=210){
            if(x>=193&&x<=207&&Math.abs(x-200)+dz==6)return Blocks.SHROOMLIGHT;
            if(dz==6&&ring<=1)return deep?Blocks.SHROOMLIGHT:Blocks.SEA_LANTERN;
            if(dz<=2&&Math.floorMod(x+dz,16)==0)return deep?Blocks.RED_NETHER_BRICKS:Blocks.BUDDING_AMETHYST;
        }
        if(y<48||d2>=rad*rad){
            if(ring==0&&d2<18*18 && y>=48 && (y==62||y==61||z==0))return deep?Blocks.SHROOMLIGHT:Blocks.SEA_LANTERN;
            return rock;
        }
        return y<48+pile?Blocks.SOUL_SAND:Blocks.AIR;
    }
    @Override public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk,Blender blender,RandomState random,StructureManager structures,WorldGenRegion region,Set<Holder<Biome>> biomes){
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        int bx=chunk.getPos().getMinBlockX(),bz=chunk.getPos().getMinBlockZ();
        for(int a=0;a<16;a++)for(int b=0;b<16;b++){
            int x=bx+a,z=bz+b,pile=(x>8&&x<196&&Math.abs(z)<18)?sand(x,z):0;
            for(int y=0;y<128;y++){
                Block block=material(x,y,z,pile);
                if(block!=Blocks.AIR)chunk.setBlockState(pos.set(x,y,z),block.defaultBlockState());
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }
    @Override public void applyBiomeDecoration(WorldGenLevel w,ChunkAccess chunk,StructureManager structures){}
}
