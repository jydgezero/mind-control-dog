package com.mindcontroldog.arc;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;

/** An inert full-sized model on a pedestal, with no combat or item drops. */
public final class DisplaySuit extends PathfinderMob {
    public DisplaySuit(EntityType<? extends DisplaySuit> type,Level level){
        super(type,level);setNoAi(true);setPersistenceRequired();setSilent(true);
    }
    public static AttributeSupplier.Builder attributes(){return createMobAttributes().add(Attributes.MAX_HEALTH,10);}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canBreatheUnderwater(){return true;}
    @Override public boolean canFreeze(){return false;}
}
