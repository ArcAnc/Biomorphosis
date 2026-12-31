/**
 * @author ArcAnc
 * Created at: 31.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity;

import com.arcanc.biomorphosis.content.ability.AbilityCastOrigin;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.arcanc.biomorphosis.util.helper.DamageHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractAreaSpellEntity extends Entity
{
	private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(AbstractAreaSpellEntity.class, EntityDataSerializers.LONG);

	private final int duration;
	private @Nullable AbilityCastOrigin origin;
	private @Nullable LivingEntity owner;

	protected AbstractAreaSpellEntity(EntityType<? extends AbstractAreaSpellEntity> type, Level level, int duration)
	{
		super(type, level);
		this.duration = duration;
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	@Override
	protected final void defineSynchedData(SynchedEntityData.Builder builder)
	{
		builder.define(START, 0L);
	}

	protected final boolean place(LivingEntity caster, AbilityCastOrigin origin, Vec3 point)
	{
		if (!(this.level() instanceof ServerLevel level) || caster.level() != level || !caster.isAlive() ||
				!origin.ownerId().equals(caster.getUUID()) || origin.copy() ||
				!LoadedBlockShapes.loaded(level, BlockPos.containing(point)) || !level.getWorldBorder().isWithinBounds(point))
			return false;

		this.owner = caster;
		this.origin = origin;
		this.entityData.set(START, level.getGameTime());
		this.setPos(point);
		return level.addFreshEntity(this);
	}

	public final long age()
	{
		return this.level().getGameTime() - this.entityData.get(START);
	}

	public final boolean ownedBy(LivingEntity entity)
	{
		return this.origin != null && this.origin.ownerId().equals(entity.getUUID());
	}

	@Override
	public final void tick()
	{
		super.tick();
		if (!(this.level() instanceof ServerLevel level) || this.isRemoved())
			return;

		long age = age();
		if (this.origin == null || age < 0 || age >= this.duration || !validPosition(level))
		{
			this.discard();
			return;
		}

		if (this.owner != null && (this.owner.level() != level || this.owner.isDeadOrDying() ||
				this.owner.getRemovalReason() == RemovalReason.CHANGED_DIMENSION || this.owner.getRemovalReason() == RemovalReason.KILLED))
		{
			this.discard();
			return;
		}

		if (this.owner == null || this.owner.isRemoved())
			this.owner = level.getEntity(this.origin.ownerId()) instanceof LivingEntity living ? living : null;

		if (this.owner == null)
		{
			if (!this.getType().canSerialize())
				this.discard();
			return;
		}
		if (!this.owner.isAlive())
			this.discard();
		else
			apply(level, this.owner, this.origin, (int)age);
	}

	protected boolean validPosition(ServerLevel level)
	{
		return true;
	}

	public abstract AABB dangerBounds();

	protected abstract void apply(ServerLevel level, LivingEntity caster, AbilityCastOrigin origin, int age);

	protected final void damage(ResourceKey<DamageType> type, LivingEntity caster, LivingEntity target, float amount)
	{
		DamageSource source = new DamageSource(this.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).
				getOrThrow(type), this, caster);
		DamageHelper.dealDamage(source, amount, target);
	}

	@Override
	protected final void addAdditionalSaveData(CompoundTag tag)
	{
		if (this.origin == null)
			return;
		tag.putUUID("owner", this.origin.ownerId());
		tag.putUUID("cast", this.origin.castId());
		tag.putLong("started_at", this.entityData.get(START));
	}

	@Override
	protected final void readAdditionalSaveData(CompoundTag tag)
	{
		this.owner = null;
		this.origin = tag.hasUUID("owner") && tag.hasUUID("cast") && tag.contains("started_at") ?
				new AbilityCastOrigin(tag.getUUID("cast"), tag.getUUID("owner"), false) : null;
		this.entityData.set(START, tag.getLong("started_at"));
	}

	@Override
	public final boolean canUsePortal(boolean allowPassengers)
	{
		return false;
	}

	@Override
	public final boolean isPushedByFluid(FluidType type)
	{
		return false;
	}
}
