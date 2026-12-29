package com.mindcontroldog.ant;
import com.mindcontroldog.ant.mix.*;

import com.google.gson.Gson;
import com.mindcontroldog.titan.Titan;
import com.mojang.serialization.Codec;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.saveddata.*;
import net.minecraft.world.level.storage.DerivedLevelData;
import static com.mindcontroldog.MindControlDogMod.id;

public final class Passage extends SavedData {
    private record Return(String dim,double x,double y,double z,float yaw,float pitch,UUID boss){}
    private static final class Room {
        String home;int cx,cz;boolean cleared,slain;
        Room(Titan t){locate(t);}
        void locate(Titan t){
            home=t.level().dimension().identifier().toString();cx=t.blockPosition().getX()>>4;cz=t.blockPosition().getZ()>>4;
        }
    }
    private static final class Index {
        Map<UUID,Room> rooms=new HashMap<>();
        Map<UUID,Return> visits=new HashMap<>();
    }
    private static final Gson GSON=new Gson();
    private final Index data;
    private final Map<UUID,UUID> requests=new HashMap<>();
    private Passage(){this(new Index());}
    private Passage(Index d){data=d;}
    static final SavedDataType<Passage> TYPE=new SavedDataType<>(id("ba_dao"),Passage::new,
        Codec.STRING.xmap(s->new Passage(GSON.fromJson(s,Index.class)),p->GSON.toJson(p.data)),null);
    private static Passage get(MinecraftServer s){return s.overworld().getDataStorage().computeIfAbsent(TYPE);}
    static void died(Titan t){
        var m=get(((ServerLevel)t.level()).getServer());
        var r=m.data.rooms.get(t.getUUID());
        if(r!=null){r.slain=true;r.cleared=true;m.setDirty();}
    }
    public static ResourceKey<Level> key(UUID boss){return ResourceKey.create(Registries.DIMENSION,id("ba_dao/"+boss));}
    private static ServerLevel home(MinecraftServer s,String name){
        return s.getLevel(ResourceKey.create(Registries.DIMENSION,Identifier.parse(name)));
    }
    // A distinct Level, region directory and chunk generator for each individual Titan.
    private static ServerLevel create(MinecraftServer s,UUID boss){
        var key=key(boss);
        if(s.getLevel(key)!=null)return s.getLevel(key);
        var access=(ServerWorlds)s;
        var world=s.getWorldData();
        var type=s.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE)
            .getOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE,id("ba_dao")));
        var stem=new LevelStem(type,new Tunnel(s.registryAccess(),boss));
        var w=new ServerLevel(s,access.antExecutor(),access.antStorage(),
            new DerivedLevelData(world,world.overworldData()),key,stem,List.of(),false);
        access.antLevels().put(key,w);
        s.getPlayerList().addWorldborderListener(w);
        return w;
    }
    public static void restore(MinecraftServer s){
        var d=get(s).data;
        // Reopen occupied worlds before players reconnect. Empty ones reopen on demand.
        for(Return r:d.visits.values())create(s,r.boss);
    }
    public static void request(ServerPlayer p,Titan t){
        if(p.level()!=t.level()||!Sizes.tiny(p)||p.isSpectator()||!t.isAlive()||p.distanceToSqr(t)>64)return;
        var m=get(p.level().getServer());
        if(!m.data.visits.containsKey(p.getUUID()))m.requests.put(p.getUUID(),t.getUUID());
    }
    private static boolean move(ServerPlayer p,ServerLevel w,double x,double y,double z,float yaw,float pitch){
        w.getChunk(((int)Math.floor(x))>>4,((int)Math.floor(z))>>4);
        p.stopRiding();
        boolean ok=p.teleportTo(w,x,y,z,Set.of(),yaw,pitch,true);
        if(ok){p.setDeltaMovement(0,0,0);p.fallDistance=0;}
        return ok;
    }
    private void enter(ServerPlayer p,UUID boss){
        var s=p.level().getServer();
        if(!(p.level().getEntity(boss) instanceof Titan t)||!t.isAlive()||!Sizes.tiny(p)||p.distanceToSqr(t)>64||!p.isAlive())return;
        Room r=data.rooms.computeIfAbsent(boss,k->new Room(t));
        if(r.cleared)return;
        r.locate(t);
        track(s,boss,r);
        var w=create(s,boss);
        var origin=new Return(p.level().dimension().identifier().toString(),p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot(),boss);
        if(move(p,w,.5,48,.5,-90,0)){
            data.visits.put(p.getUUID(),origin);setDirty();
            p.sendSystemMessage(Component.translatable("ant.enter"));
        }
    }
    private void leave(ServerPlayer p,Return origin,boolean victory){
        var w=home(p.level().getServer(),origin.dim);
        if(w!=null){
            // Preserve the entry point unless a new solid block occupies it.
            if(Sizes.wearing(p))Sizes.set(p,0,true);
            w.getChunk(((int)Math.floor(origin.x))>>4,((int)Math.floor(origin.z))>>4);
            double y=origin.y;
            for(int i=0;i<16&&!w.noCollision(p,p.getBoundingBox().move(origin.x-p.getX(),y-p.getY(),origin.z-p.getZ()));i++)y++;
            if(!move(p,w,origin.x,y,origin.z,origin.yaw,origin.pitch))return;
        }else{
            var over=p.level().getServer().overworld();
            var at=over.getRespawnData().pos();
            if(!move(p,over,at.getX()+.5,at.getY(),at.getZ()+.5,0,0))return;
        }
        data.visits.remove(p.getUUID());setDirty();
        p.sendSystemMessage(Component.translatable(victory?"ant.win":"ant.back"));
    }
    private void track(MinecraftServer s,UUID boss,Room room){
        var e=s.overworld().getEntityInAnyDimension(boss);
        if(e instanceof Titan t){
            if(room.cleared){
                if(t.isAlive())t.kill((ServerLevel)t.level());
                if(!t.isAlive()){room.slain=true;setDirty();}return;
            }
            if((t.blockPosition().getX()>>4)!=room.cx||(t.blockPosition().getZ()>>4)!=room.cz||
                !t.level().dimension().identifier().toString().equals(room.home)){room.locate(t);setDirty();}
        }
        var w=home(s,room.home);
        if(w!=null)w.getChunkSource().addTicketWithRadius(TicketType.PORTAL,new ChunkPos(room.cx,room.cz),2);
    }
    public static void tick(MinecraftServer s){
        var m=get(s);
        m.requests.forEach((id,boss)->{
            var p=s.getPlayerList().getPlayer(id);
            if(p!=null)m.enter(p,boss);
        });
        m.requests.clear();
        var active=new HashSet<UUID>();
        for(ServerPlayer p:List.copyOf(s.getPlayerList().getPlayers())){
            Sizes.maintain(p);
            var origin=m.data.visits.get(p.getUUID());
            if(origin==null||!p.isAlive())continue;
            var room=m.data.rooms.get(origin.boss);
            var w=p.level();
            if(w.dimension()!=key(origin.boss)){
                m.data.visits.remove(p.getUUID());m.setDirty();continue;
            }
            if(active.add(origin.boss)&&s.getTickCount()%20==0&&!room.cleared)m.track(s,origin.boss,room);
            if(!room.cleared&&p.getX()>160){
                int count=0;
                for(var part:Tunnel.CORE.entrySet())if(w.getBlockState(part.getKey()).is(part.getValue()))count++;
                if(count==0){
                    room.cleared=true;m.setDirty();m.track(s,origin.boss,room);
                    w.sendParticles(ParticleTypes.EXPLOSION_EMITTER,200,50,0,1,0,0,0,0);
                }else if(s.getTickCount()%20==0)p.sendSystemMessage(Component.translatable("ant.left",count),true);
            }
            if(room.cleared||p.getX()>=-4.5&&p.getX()<=-2.85&&Math.abs(p.getZ()-.5)<3.6&&p.getY()>=47&&p.getY()<54){
                m.leave(p,origin,room.cleared);
            }else if(p.getX()<22&&s.getTickCount()%3==0){
                w.sendParticles(ParticleTypes.REVERSE_PORTAL,-3.45,50.7,.5,36,.03,1.48,1.77,.035);
            }
        }
        if(s.getTickCount()%20==0)m.data.rooms.forEach((boss,r)->{if(r.cleared&&!r.slain)m.track(s,boss,r);});
    }
}
