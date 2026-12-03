/**
 * @author ArcAnc
 * Created at: 10.07.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity;

import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChamber;
import com.arcanc.biomorphosis.content.entity.ai.goals.SwarmHurtByTargetGoal;
import com.arcanc.biomorphosis.content.entity.ai.targeting.SwarmTargeting;
import com.arcanc.biomorphosis.content.network.packets.C2SLarvaMorphAction;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import com.arcanc.pulselib.content.animatable.AnimManagerKey;
import com.arcanc.pulselib.content.animatable.ControllerState;
import com.arcanc.pulselib.content.animatable.PAnimatable;
import com.arcanc.pulselib.content.animatable.PAnimationManager;
import com.arcanc.pulselib.content.model.animation.PRawAnimation;
import com.arcanc.pulselib.util.helpers.PLibHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class Larva extends Monster implements PAnimatable<Larva>
{
	private static final EntityDataAccessor<Integer> GROWTH_STATE = SynchedEntityData.defineId(Larva.class, EntityDataSerializers.INT);
	private static final double ANCHOR_RADIUS = 0.49;
	private static final double CRAWL_SPEED = 0.035;
	private @Nullable LarvaGrowth growth;
	private @Nullable Vec3 crawlTarget;
	private int crawlPause;

	private final PAnimationManager<Larva> manager = PLibHelper.createManager(this);

	private static final PRawAnimation ATTACK = PRawAnimation.begin().thenPlay("attack").build();
	private static final PRawAnimation WALK = PRawAnimation.begin().thenLoop("walk").build();
	private static final PRawAnimation IDLE = PRawAnimation.begin().thenLoop("idle").build();
	private static final PRawAnimation MORPHING = PRawAnimation.begin().thenLoop("morphing").build();
	private static final PRawAnimation DEATH = PRawAnimation.begin().thenHold("death").build();

	public Larva(EntityType<? extends Monster> type, Level level)
	{
		super(type, level);
	}

	public void initializeGrowth(BlockPos chamber, BlockPos anchor)
	{
		this.growth = new LarvaGrowth(chamber, anchor);
		setGrowthState(GrowthState.IDLE);
		setNoAi(true);
		setNoGravity(true);
		setPersistenceRequired();
	}

	public boolean isFromChamber(BlockPos chamber)
	{
		return this.growth != null && this.growth.chamber().equals(chamber);
	}

	public Optional<BlockPos> getChamberAnchor()
	{
		return Optional.ofNullable(this.growth).map(LarvaGrowth :: anchor);
	}

	void setGrowthState(GrowthState state)
	{
		this.entityData.set(GROWTH_STATE, state.ordinal());
		if (state == GrowthState.MORPHING)
		{
			this.crawlTarget = null;
			setDeltaMovement(Vec3.ZERO);
		}
	}

	private boolean isChamberLarva()
	{
		return this.entityData.get(GROWTH_STATE) != GrowthState.WILD.ordinal();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder)
	{
		super.defineSynchedData(builder);
		builder.define(GROWTH_STATE, GrowthState.WILD.ordinal());
	}

	@Override
	public void tick()
	{
		super.tick();
		if (!isAlive() || this.growth == null || !(level() instanceof ServerLevel level))
			return;

		if (!(BlockHelper.getLoadedBlockEntity(level, this.growth.chamber()) instanceof MultiblockChamber chamber) ||
				!chamber.hasBroodMember(getUUID()))
		{
			kill();
			return;
		}

		Vec3 anchor = Vec3.atBottomCenterOf(this.growth.anchor());
		if (position().distanceToSqr(anchor) > ANCHOR_RADIUS * ANCHOR_RADIUS + 1.0E-7)
			setPos(anchor);
		if (this.entityData.get(GROWTH_STATE) != GrowthState.MORPHING.ordinal())
			crawlAround(anchor);
		this.growth.tick(this, level, chamber);
	}

	private void crawlAround(Vec3 anchor)
	{
		if (this.crawlPause > 0)
		{
			this.crawlPause--;
			return;
		}
		if (this.crawlTarget == null)
		{
			double angle = this.random.nextDouble() * Math.PI * 2;
			double radius = 0.24 + this.random.nextDouble() * 0.18;
			this.crawlTarget = anchor.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
		}

		Vec3 before = position();
		Vec3 offset = this.crawlTarget.subtract(before);
		double distance = offset.length();
		Vec3 step = distance > CRAWL_SPEED ? offset.scale(CRAWL_SPEED / distance) : offset;
		if (step.horizontalDistanceSqr() > 1.0E-7)
		{
			float yaw = (float) Math.toDegrees(Mth.atan2(-step.x, step.z));
			setYRot(yaw);
			setYHeadRot(yaw);
			this.yBodyRot = yaw;
		}
		move(MoverType.SELF, step);
		if (distance <= CRAWL_SPEED || position().distanceToSqr(before) < 1.0E-7)
		{
			this.crawlTarget = null;
			this.crawlPause = 20 + this.random.nextInt(36);
		}
	}

	@Override
	public void move(MoverType type, Vec3 movement)
	{
		if (this.growth != null)
		{
			if (this.entityData.get(GROWTH_STATE) == GrowthState.MORPHING.ordinal())
			{
				setDeltaMovement(Vec3.ZERO);
				return;
			}
			Vec3 anchor = Vec3.atBottomCenterOf(this.growth.anchor());
			Vec3 offset = position().add(movement).subtract(anchor);
			if (offset.lengthSqr() > ANCHOR_RADIUS * ANCHOR_RADIUS)
				movement = anchor.add(offset.normalize().scale(ANCHOR_RADIUS)).subtract(position());
		}
		super.move(type, movement);
	}

	@Override
	public boolean isPushable()
	{
		return !isChamberLarva() && super.isPushable();
	}

	@Override
	protected void pushEntities()
	{
		if (!isChamberLarva())
			super.pushEntities();
	}

	@Override
	protected boolean shouldDespawnInPeaceful()
	{
		return !isChamberLarva() && super.shouldDespawnInPeaceful();
	}

	@Override
	public boolean canUsePortal(boolean allowPassengers)
	{
		return !isChamberLarva() && super.canUsePortal(allowPassengers);
	}

	@Override
	public boolean canBeLeashed()
	{
		return !isChamberLarva() && super.canBeLeashed();
	}

	@Override
	public boolean startRiding(Entity vehicle, boolean force)
	{
		return !isChamberLarva() && super.startRiding(vehicle, force);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand)
	{
		if (!isChamberLarva())
			return super.mobInteract(player, hand);
		if (!isAlive() || hand != InteractionHand.MAIN_HAND || player.isSpectator())
			return InteractionResult.PASS;
		if (this.growth != null && level() instanceof ServerLevel level)
			this.growth.interact(this, level, player, player.getItemInHand(hand));
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	public void handleMorphGuiAction(ServerPlayer player, C2SLarvaMorphAction request)
	{
		if (this.growth == null || !isAlive() || !player.isAlive() || player.isSpectator() ||
				player.level() != level() || !player.canInteractWithEntity(this, 0) || !player.hasLineOfSight(this))
			return;

		if (request.action() == C2SLarvaMorphAction.Action.START)
			request.recipe().ifPresent(recipe -> startMorph(player, recipe));
		else if (request.action() == C2SLarvaMorphAction.Action.REFUND)
			this.growth.refund(this, player);
		this.growth.sendView(this, player, request.page(), false);
	}

	boolean startMorph(Player player, ResourceLocation recipe)
	{
		return this.growth != null && level() instanceof ServerLevel level &&
				this.growth.startMorph(this, level, player, recipe);
	}

	@Override
	public void remove(RemovalReason reason)
	{
		super.remove(reason);
		if (reason.shouldDestroy() && this.growth != null && level() instanceof ServerLevel level &&
				BlockHelper.getLoadedBlockEntity(level, this.growth.chamber()) instanceof MultiblockChamber chamber)
			chamber.releaseLarva(getUUID());
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag)
	{
		super.addAdditionalSaveData(tag);
		if (this.growth != null)
			tag.put("chamber_growth", this.growth.save(registryAccess()));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag)
	{
		super.readAdditionalSaveData(tag);
		if (tag.contains("chamber_growth", Tag.TAG_COMPOUND))
		{
			this.growth = LarvaGrowth.load(this, tag.getCompound("chamber_growth"), registryAccess());
			setNoAi(true);
			setNoGravity(true);
			setPersistenceRequired();
		}
	}

	@Override
	protected void registerGoals()
	{
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(0, new MeleeAttackGoal(this, 1.1f, false));
		this.targetSelector.addGoal(1, new SwarmHurtByTargetGoal(this, 24));
		this.targetSelector.addGoal(2, new HurtByTargetGoal(this).setAlertOthers());
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
				this,
				Mob.class,
				5,
				true,
				true,
				entity -> SwarmTargeting.isValidSwarmEnemy(this, entity)));

		this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	@Override
	public void registerAnimationControllers(PAnimationManager.PAnimationRegistrar<Larva> registrar)
	{
		registrar.add("animController", () -> state ->
				{
					Larva animatable = state.animatable();
					if (animatable.isAlive() && animatable.entityData.get(GROWTH_STATE) == GrowthState.MORPHING.ordinal())
						state.controller().play(MORPHING);
					else if (animatable.swinging)
						state.controller().play(ATTACK);
					else
						state.controller().play(animatable.walkAnimation.isMoving() ? WALK : IDLE);
					return state.controller().getState();
				}).
				add("deathController", () -> state ->
				{
					if (!state.animatable().isDeadOrDying())
						return ControllerState.STOP;
					state.controller().play(DEATH);
					return ControllerState.PLAY;
				});
	}

	@Override
	protected SoundEvent getDeathSound()
	{
		return Registration.EntityReg.MOB_LARVA.getSounds().getDeathSound().get();
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound()
	{
		return Registration.EntityReg.MOB_LARVA.getSounds().getIdleSound().get();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource damageSource)
	{
		return Registration.EntityReg.MOB_LARVA.getSounds().getHurtSound().get();
	}

	@Override
	public PAnimationManager<Larva> getAnimationManager(AnimManagerKey key)
	{
		return this.manager;
	}

	enum GrowthState
	{
		WILD,
		IDLE,
		FEEDING,
		READY,
		MORPHING
	}
}
