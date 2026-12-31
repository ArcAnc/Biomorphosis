/**
 * @author ArcAnc
 * Created at: 30.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.srf;

import com.arcanc.biomorphosis.content.ability.AbilityCastAnimations;
import com.arcanc.biomorphosis.content.ability.IMobCastVisuals;
import com.arcanc.biomorphosis.content.entity.ai.brain.SeerBrain;
import com.arcanc.pulselib.content.animatable.AnimManagerKey;
import com.arcanc.pulselib.content.animatable.PAnimatable;
import com.arcanc.pulselib.content.animatable.PAnimationManager;
import com.arcanc.pulselib.content.model.animation.PAnimationType;
import com.arcanc.pulselib.content.model.animation.PRawAnimation;
import com.arcanc.pulselib.util.helpers.PLibHelper;
import com.mojang.serialization.Dynamic;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class Seer extends AbstractPalladin implements PAnimatable<Seer>, IMobCastVisuals
{
	public static final String CONTROLLER = "animController";
	private static final EntityDataAccessor<String> CAST_ANIMATION = SynchedEntityData.defineId(Seer.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Long> CAST_START = SynchedEntityData.defineId(Seer.class, EntityDataSerializers.LONG);
	private static final PRawAnimation IDLE = PRawAnimation.begin().thenLoop("idle").build();
	private static final PRawAnimation WALK = PRawAnimation.begin().thenLoop("walk").build();

	private final PAnimationManager<Seer> manager = PLibHelper.createManager(this);
	private @Nullable Gesture pendingGesture;
	private boolean resetGesture;

	public Seer(EntityType<? extends PathfinderMob> type, Level level)
	{
		super(type, level);
	}

	@Override
	protected void registerGoals()
	{
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0f));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	@Override
	protected Brain<?> makeBrain(Dynamic<?> data)
	{
		return SeerBrain.create(data);
	}

	@Override
	@SuppressWarnings("unchecked")
	public Brain<Seer> getBrain()
	{
		return (Brain<Seer>)super.getBrain();
	}

	@Override
	protected void customServerAiStep()
	{
		if (this.level() instanceof ServerLevel level)
			getBrain().tick(level, this);
		super.customServerAiStep();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder)
	{
		super.defineSynchedData(builder);
		builder.define(CAST_ANIMATION, AbilityCastAnimations.NONE.toString());
		builder.define(CAST_START, 0L);
	}

	@Override
	public void setCastAnimation(ResourceLocation animation, long startedAt)
	{
		this.entityData.set(CAST_ANIMATION, animation.toString());
		this.entityData.set(CAST_START, startedAt);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key)
	{
		super.onSyncedDataUpdated(key);
		if (!this.level().isClientSide() || !CAST_ANIMATION.equals(key) && !CAST_START.equals(key))
			return;

		String animation = this.entityData.get(CAST_ANIMATION);
		for (Gesture gesture : Gesture.values())
			if (gesture.id.toString().equals(animation))
			{
				playGesture(gesture);
				return;
			}

		this.pendingGesture = null;
		this.resetGesture = true;
	}

	public long gestureAge(Gesture gesture)
	{
		return gesture.id.toString().equals(this.entityData.get(CAST_ANIMATION)) ?
				this.level().getGameTime() - this.entityData.get(CAST_START) : -1;
	}

	public long currentGestureAge()
	{
		return AbilityCastAnimations.NONE.toString().equals(this.entityData.get(CAST_ANIMATION)) ?
				-1 : this.level().getGameTime() - this.entityData.get(CAST_START);
	}

	public boolean hasPendingGesture()
	{
		return this.pendingGesture != null;
	}

	public void playGesture(Gesture gesture)
	{
		this.pendingGesture = gesture;
		this.resetGesture = true;
	}

	@Override
	public void registerAnimationControllers(PAnimationManager.PAnimationRegistrar<Seer> registrar)
	{
		registrar.add(CONTROLLER, () -> state ->
		{
			Seer seer = state.animatable();
			if (seer.resetGesture)
			{
				state.controller().stop();
				seer.resetGesture = false;
			}
			if (seer.pendingGesture != null)
			{
				state.controller().play(seer.pendingGesture.animation);
				seer.pendingGesture = null;
			}
			else if (state.controller().isStopped() || state.controller().getCurrentStage() == null ||
					state.controller().getCurrentStage().animationType() == PAnimationType.CYCLE)
				state.controller().play(seer.walkAnimation.isMoving() ? WALK : IDLE);
			return state.controller().getState();
		});
	}

	@Override
	public PAnimationManager<Seer> getAnimationManager(AnimManagerKey key)
	{
		return this.manager;
	}

	public enum Gesture
	{
		STAR_LANCE(AbilityCastAnimations.STAR_LANCE),
		CONSTELLATION(AbilityCastAnimations.CONSTELLATION),
		COLLAPSE(AbilityCastAnimations.COLLAPSE),
		FORETELLING(AbilityCastAnimations.FORETELLING),
		ELUSIVE_STAR(AbilityCastAnimations.ELUSIVE_STAR);

		private final ResourceLocation id;
		private final PRawAnimation animation;

		Gesture(ResourceLocation id)
		{
			this.id = id;
			this.animation = PRawAnimation.begin().thenPlay(id.getPath()).build();
		}
	}
}
