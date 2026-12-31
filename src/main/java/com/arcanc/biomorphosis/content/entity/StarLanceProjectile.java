/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity;

import com.arcanc.biomorphosis.content.ability.AbilityCastOrigin;
import com.arcanc.biomorphosis.content.registration.DamageTypeReg;
import com.arcanc.biomorphosis.content.registration.EntityReg;
import com.arcanc.biomorphosis.util.geometry.LoadedBlockShapes;
import com.arcanc.biomorphosis.util.helper.DamageHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class StarLanceProjectile extends Projectile
{
	public static final double TRAIL_LENGTH = 3.6d;
	private static final float SPEED = 2.6f;
	private static final float DAMAGE = 8.0f;
	private static final int MAX_HITS = 3;
	private static final int MAX_CONTACTS_PER_TICK = 16;
	private static final int LIFETIME = 60;
	private static final double RANGE = 40.0d;

	private final Set<UUID> struck = new HashSet<>();
	private final Set<Integer> contacts = new HashSet<>();
	private final Set<BlockPos> ignoredBlocks = new HashSet<>();
	private final long expiresAt;
	private double remaining = RANGE;
	private @Nullable AbilityCastOrigin origin;

	public StarLanceProjectile(EntityType<? extends StarLanceProjectile> type, Level level)
	{
		super(type, level);
		this.expiresAt = level.getGameTime() + LIFETIME;
		this.setNoGravity(true);
	}

	public static boolean launch(LivingEntity caster, LivingEntity target, AbilityCastOrigin origin)
	{
		if (!(caster.level() instanceof ServerLevel level) || target.level() != level || !target.isAlive())
			return false;

		Vec3 start = caster.getEyePosition().add(0, -0.32d, 0);
		Vec3 direction = target.getBoundingBox().getCenter().subtract(start);
		if (direction.lengthSqr() < 1.0E-8d)
			return false;

		StarLanceProjectile lance = new StarLanceProjectile(EntityReg.STAR_LANCE.getEntityHolder().get(), level);
		lance.setOwner(caster);
		lance.origin = origin;
		lance.setPos(start);
		lance.shoot(direction.x, direction.y, direction.z, SPEED, 0);
		return level.addFreshEntity(lance);
	}

	public @Nullable AbilityCastOrigin origin()
	{
		return this.origin;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance)
	{
		// The narrow collision box would otherwise hide the lance beyond 10.24 blocks at normal settings.
		double range = SectionPos.sectionToBlockCoord(this.getType().clientTrackingRange()) * getViewScale();
		return distance < range * range;
	}

	@Override
	public AABB getBoundingBoxForCulling()
	{
		Vec3 trail = this.getDeltaMovement().normalize().scale(-TRAIL_LENGTH);
		AABB bounds = super.getBoundingBoxForCulling().expandTowards(trail);
		if (this.tickCount > 0)
			bounds = bounds.expandTowards(this.getPosition(0).subtract(this.position()));
		return bounds.inflate(0.7d);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder)
	{
	}

	@Override
	public void tick()
	{
		super.tick();
		if (this.level() instanceof ServerLevel level)
		{
			if (level.getGameTime() >= this.expiresAt || this.remaining <= 0)
				this.discard();
			else
				fly(level);
		}
		else
			this.setPos(this.position().add(this.getDeltaMovement()));
	}

	private void fly(ServerLevel level)
	{
		double timeLeft = 1.0d;
		this.contacts.clear();
		this.ignoredBlocks.clear();
		for (int i = 0; i < MAX_CONTACTS_PER_TICK && !this.isRemoved(); i++)
		{
			Vec3 velocity = this.getDeltaMovement();
			double speed = velocity.length();
			if (speed < 1.0E-7d || timeLeft <= 0 || this.remaining <= 0)
				break;

			Vec3 start = this.position();
			Vec3 end = start.add(velocity.scale(Math.min(timeLeft, this.remaining / speed)));
			@Nullable BlockHitResult block = LoadedBlockShapes.clip(level, new ClipContext(start, end,
					ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)
			{
				@Override
				public VoxelShape getBlockShape(BlockState state, BlockGetter world, BlockPos pos)
				{
					return ignoredBlocks.contains(pos) ? Shapes.empty() : super.getBlockShape(state, world, pos);
				}
			}).orElse(null);
			if (block == null)
			{
				this.discard();
				return;
			}

			HitResult hit = nearestHit(level, start, block);
			Vec3 point = hit.getLocation();
			double distance = start.distanceTo(point);
			this.remaining -= distance;
			timeLeft -= distance / speed;
			this.setPos(point);
			if (hit.getType() == HitResult.Type.MISS)
				break;

			if (hit instanceof EntityHitResult entityHit)
				this.contacts.add(entityHit.getEntity().getId());
			else
				this.ignoredBlocks.add(block.getBlockPos().immutable());

			if (!EventHooks.onProjectileImpact(this, hit) && !this.isRemoved())
				this.hitTargetOrDeflectSelf(hit);
		}
		if (this.remaining <= 1.0E-7d)
			this.discard();
	}

	private HitResult nearestHit(ServerLevel level, Vec3 start, BlockHitResult block)
	{
		Vec3 end = block.getLocation();
		double radius = this.getBbWidth() * 0.5d;
		HitResult closest = block;
		double best = start.distanceToSqr(end);
		for (Entity entity : level.getEntities(this, new AABB(start, end).inflate(radius),
				candidate -> !this.contacts.contains(candidate.getId()) && this.canHitEntity(candidate)))
		{
			AABB bounds = entity.getBoundingBox().inflate(radius);
			@Nullable Vec3 point = bounds.contains(start) ? start : bounds.clip(start, end).orElse(null);
			if (point != null && start.distanceToSqr(point) < best)
			{
				best = start.distanceToSqr(point);
				closest = new EntityHitResult(entity, point);
			}
		}
		return closest;
	}

	@Override
	protected boolean canHitEntity(Entity target)
	{
		@Nullable Entity owner = this.getOwner();
		return owner != null && target != owner && !owner.isAlliedTo(target) && !this.struck.contains(target.getUUID()) &&
				super.canHitEntity(target);
	}

	@Override
	protected void onHitEntity(EntityHitResult result)
	{
		Entity target = result.getEntity();
		@Nullable Entity owner = this.getOwner();
		if (owner == null || owner == target || owner.isAlliedTo(target) || !this.struck.add(target.getUUID()))
			return;

		DamageSource source = new DamageSource(this.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).
				getOrThrow(DamageTypeReg.STAR_LANCE), this, owner);
		DamageHelper.dealDamage(source, DAMAGE, target);
		impact(result.getLocation());
		if (this.struck.size() >= MAX_HITS || !(target instanceof LivingEntity))
			this.discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult result)
	{
		super.onHitBlock(result);
		impact(result.getLocation());
		this.discard();
	}

	private void impact(Vec3 point)
	{
		if (this.level() instanceof ServerLevel level)
			level.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 7, 0.09d, 0.09d, 0.09d, 0.12d);
	}
}
