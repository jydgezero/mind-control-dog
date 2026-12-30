package com.mindcontroldog.arc;

import java.util.Optional;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import static net.minecraft.world.level.block.Blocks.*;
import static com.mindcontroldog.MindControlDogMod.id;

public final class Abyss extends Structure {
    public static final MapCodec<Abyss> CODEC=simpleCodec(Abyss::new);
    private static final StructureType<Abyss> TYPE=Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
        id("deep_sea_base"),()->CODEC);
    private static final StructurePieceType HULL=Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
        id("deep_sea_hull"),(StructurePieceType.ContextlessType)Hull::new);
    public static void init(){}
    public Abyss(StructureSettings s){super(s);}
    @Override public StructureType<?> type(){return TYPE;}
    @Override public Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        int x=c.chunkPos().getMinBlockX()+8,z=c.chunkPos().getMinBlockZ()+8;
        int y=c.chunkGenerator().getFirstFreeHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,c.heightAccessor(),c.randomState());
        int sea=c.chunkGenerator().getSeaLevel();
        if(y>sea-19 || y<c.heightAccessor().getMinY()+10)return Optional.empty();
        BlockPos center=new BlockPos(x,y+2,z);
        return Optional.of(new GenerationStub(center,b->b.addPiece(new Hull(center))));
    }
    public static final class Hull extends StructurePiece {
        private int spawned;
        public Hull(BlockPos c){
            super(HULL,0,new BoundingBox(c.getX()-24,c.getY()-10,c.getZ()-24,c.getX()+24,c.getY()+15,c.getZ()+24));
        }
        Hull(CompoundTag tag){super(HULL,tag);spawned=tag.getIntOr("Pilots",0);}
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext ctx,CompoundTag tag){
            tag.putInt("Pilots",spawned);
        }
        private static final Block DARK=POLISHED_DEEPSLATE, EDGE=POLISHED_BLACKSTONE, WHITE=SMOOTH_QUARTZ;
        private static final Block LIT=SEA_LANTERN, BRASS=CUT_COPPER.waxed().unaffected(), GLASS=STAINED_GLASS.lightBlue();
        private static final Block STRIPE=CONCRETE.cyan(), RED=CONCRETE.red();
        // Coordinates are relative to the reactor deck. Only the current chunk is ever written.
        public static BlockState plan(int x,int y,int z){
            int a=Math.abs(x), b=Math.abs(z), max=Math.max(a,b), min=Math.min(a,b);
            double r=Math.hypot(x,z);
            boolean rib=min<=1 || Math.abs(a-b)<=1;
            boolean gate=a<=3 && b>=18;
            boolean leg=(a>=11&&a<=15&&b>=10&&b<=14)||(a<=2&&b>=16&&b<=20)||(b<=2&&a>=16&&a<=20);
            if(y< -3)return leg?(y%4==0?BRASS:DARK).defaultBlockState():null;
            if(r>21.9 && !gate && !(rib&&r<23.8))return null;
            Block block=null;
            if(y<0){
                if(y==-3 && r>18 && !leg)return null;
                block=y==-1&&r>=20?BRASS:rib?EDGE:DARK;
            }else if(y==0){
                block=deck(x,z,r,rib);
            }else if(gate){
                if(y>6)return b<=20 && y<=10 ? (y==7?LIT:EDGE).defaultBlockState() : null;
                block=AIR;
                if(y>=5)block=y==6?(a==3?BRASS:EDGE):a==0?LIT:WHITE;
                else if(a==3)block=y==2?LIT:DARK;
                else if(b==24 || b==19){
                    if(a==0 && y<=2) return COPPER_DOOR.waxed().unaffected().defaultBlockState()
                        .setValue(DoorBlock.FACING,z>0?Direction.SOUTH:Direction.NORTH)
                        .setValue(DoorBlock.HALF,y==1?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER);
                    block=y==3&&a==0?LIT:a==2?BRASS:WHITE;
                }else if(b==23 && a==2 && y==2)block=LIT;
            }
            if(y>0 && block==null){
                int roof=r<4.4?15:r<7.6?14:r<10.8?13:r<14.4?12:r<17.6?11:r<19.6?10:8;
                if(y>roof)return null;
                // The stepped roof has a continuous inner skin, even where a step is two blocks tall.
                if(y>=roof-1 || (r>19 && y>=7)){
                    block=rib?BRASS:GLASS;
                    if(y==roof-1&&rib)block=max%5==0?LIT:WHITE;
                    if(r<3.5)block=r<2?LIT:BRASS;
                    if(r>20)block=y==7?LIT:EDGE;
                }else if(r>=20.4){
                    block=rib || r>21.9?EDGE:y==1||y==6?BRASS:GLASS;
                    if(rib&&y==3)block=LIT;
                }else{
                    block=inside(x,y,z,r);
                }
            }
            return block==null?null:block.defaultBlockState();
        }
        static Block deck(int x,int z,double r,boolean rib){
            int a=Math.abs(x),b=Math.abs(z);
            if(a<=3&&b>=18)return a==2?LIT:a==3?EDGE:IRON_BLOCK;
            if(r>20)return EDGE;
            if(r<=1.5)return LIT;
            if(r<2.5)return STAINED_GLASS.lightBlue();
            if(r<3.5)return IRON_BLOCK;
            if(r<4.5)return BRASS;
            if(r<5.5)return DARK;
            if(r<6.4)return rib?WHITE:LIT;
            if(r<7.2||r>=17&&r<18)return EDGE;
            if(r>=18)return r<19?STRIPE:DARK;
            if(Math.min(a,b)==2)return (a+b)%4==0?LIT:BRASS;
            if(Math.min(a,b)<2)return SMOOTH_STONE;
            if(Math.abs(a-b)==1)return LIT;
            if(a==13 && b==7)return LIT;
            return (a%5==0||b%5==0)?CONCRETE.lightGray():WHITE;
        }
        static Block inside(int x,int y,int z,double r){
            int a=Math.abs(x),b=Math.abs(z);
            // Suspended annular induction coils and reactor crown.
            if(y>=8 && y<=10 && r>4.7 && r<=6.5){
                if(y==9)return r<5.8?LIT:STRIPE;
                return y==10?EDGE:BRASS;
            }
            if(y>=10 && r>=5 && r<=6.5 && (x==0||z==0))return IRON_BLOCK;
            if(y>=10 && r<1.5)return y==10?LIT:STAINED_GLASS.cyan();
            if(y>=7 && y<=9 && r>12.8 && r<14.5 && (a<=1||b<=1))return y==7?LIT:WHITE;
            // Recessed suit alcoves with glass flanks, overhead strips and a lit plinth.
            if(a>=11 && a<=16 && b>=5 && b<=9 && y<=6){
                if(y==1)return a==13&&b==7?LIT:(b==5||b==9)?EDGE:BRASS;
                if(y==6)return a==13?LIT:EDGE;
                if(y==5)return (a==12||a==13)?GLASS:BRASS;
                if(a>=15)return b==7?LIT:b==6||b==8?RED:DARK;
                if(b==5||b==9)return a==11?IRON_BLOCK:GLASS;
                return AIR;
            }
            // Radial load-bearing fins, lit control banks, observation benches.
            if((a==11||a==12)&&(b==11||b==12))return y%4==0?LIT:a==b?DARK:BRASS;
            if(a>=17&&a<=18&&b>=3&&b<=8){
                if(y==1)return DARK;
                if(y==2)return b%3==0?LIT:IRON_BLOCK;
                if(y==3&&a==18)return STAINED_GLASS.cyan();
            }
            if(b>=15&&b<=16&&a>=4&&a<=9){
                if(y==1)return a%4==0?LIT:EDGE;
                if(y==2&&b==16)return RED;
            }
            if(a>=6&&a<=8&&b>=8&&b<=10&&y<3){
                if(y==1)return a==7&&b==9?LIT:DARK;
                if(a==7&&b==9)return STAINED_GLASS.lightBlue();
            }
            if(y==1 && r>=6.5 && r<7.4 && a>=3 && b>=3)return IRON_BLOCK;
            if(y==1&&r>=19&&a>3)return BRASS;
            return AIR;
        }
        private void occupant(WorldGenLevel level,BoundingBox box,BlockPos p,int index,float angle){
            if(!box.isInside(p)||(spawned&(1<<index))!=0)return;
            Mob m=index==0?ArcPack.BOSS.create(level.getLevel(),EntitySpawnReason.STRUCTURE)
                :ArcPack.DISPLAY.create(level.getLevel(),EntitySpawnReason.STRUCTURE);
            if(m==null)return;
            m.snapTo(p.getX()+.5,p.getY(),p.getZ()+.5,angle,0);
            m.setYHeadRot(angle);
            m.setYBodyRot(angle);
            m.setPersistenceRequired();
            level.addFreshEntityWithPassengers(m);
            spawned|=1<<index;
        }
        @Override public void postProcess(WorldGenLevel level,StructureManager sm,ChunkGenerator generator,
            RandomSource rng,BoundingBox clipBox,ChunkPos chunk,BlockPos unused){
            BlockPos c=new BlockPos(boundingBox.minX()+24,boundingBox.minY()+10,boundingBox.minZ()+24);
            for(int x=Math.max(-24,clipBox.minX()-c.getX());x<=Math.min(24,clipBox.maxX()-c.getX());x++)
                for(int z=Math.max(-24,clipBox.minZ()-c.getZ());z<=Math.min(24,clipBox.maxZ()-c.getZ());z++)
                    for(int y=-10;y<=15;y++){
                        var state=plan(x,y,z);
                        if(state==null)continue;
                        var pos=c.offset(x,y,z);
                        if(clipBox.isInside(pos))level.setBlock(pos,state,Block.UPDATE_CLIENTS);
                    }
            occupant(level,clipBox,c.above(),0,0);
            int i=1;
            for(int x:new int[]{-13,13})for(int z:new int[]{-7,7})
                occupant(level,clipBox,c.offset(x,2,z),i++,x<0?-90:90);
        }
    }
}
