/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.mixin;

import com.arcanc.biomorphosis.content.entity.Infestor;
import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.content.entity.Ziris;
import com.arcanc.biomorphosis.content.entity.ai.targeting.SwarmTargeting;
import com.arcanc.biomorphosis.content.entity.squad.SquadOrders;
import com.arcanc.biomorphosis.content.entity.squad.SquadPathCosts;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.Swim;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class SquadMobAiMixin
{
	@Shadow @Final public GoalSelector goalSelector;
	@Shadow @Final public GoalSelector targetSelector;
	@Unique private @Nullable SquadOrders.Order biomorphosis$order;
	@Unique private Vec3 biomorphosis$origin = Vec3.ZERO;
	@Unique private long biomorphosis$nextPath;
	@Unique private boolean biomorphosis$controlled;
	@Unique private boolean biomorphosis$attacking;
	@Unique private @Nullable GroundPathNavigation biomorphosis$floatingNavigation;
	@Unique private @Nullable SquadPathCosts biomorphosis$pathCosts;
	@Unique private @Nullable BlockPos biomorphosis$pathTarget;
	@Unique private int biomorphosis$pathFailures;
	@Unique private int biomorphosis$lastReaction = Integer.MIN_VALUE;
	@Unique private long biomorphosis$combatUntil;
	@Unique private Vec3 biomorphosis$combatOrigin = Vec3.ZERO;
	@Unique private Vec3 biomorphosis$pathCheckpoint = Vec3.ZERO;
	@Unique private long biomorphosis$nextProgressCheck;
	@Unique private long biomorphosis$ignoreFormationUntil;

	@Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
	private void biomorphosis$tickSquadOrder(CallbackInfo callback)
	{
		Mob mob = (Mob) (Object) this;
		if (!(mob.level() instanceof ServerLevel level))
			return;
		SquadOrders.Order order = SquadOrders.resolve(level, mob);
		if (order != this.biomorphosis$order)
		{
			biomorphosis$stopAttack(mob);
			this.biomorphosis$order = order;
			this.biomorphosis$origin = mob.position();
			this.biomorphosis$nextPath = level.getGameTime() + Math.floorMod(mob.getId(), 8);
			this.biomorphosis$pathTarget = null;
			this.biomorphosis$pathFailures = 0;
			this.biomorphosis$combatUntil = 0;
			this.biomorphosis$ignoreFormationUntil = 0;
			if (this.biomorphosis$controlled)
				biomorphosis$stopMovement(mob);
		}
		if (order == null || (order.kind() == SquadOrders.Kind.MOVE || order.kind() == SquadOrders.Kind.ATTACK) &&
				!level.dimension().equals(order.dimension()) ||
				order.kind() == SquadOrders.Kind.FREE && mob.distanceToSqr(this.biomorphosis$origin) <=
						(this.biomorphosis$controlled ? 196 : 256))
		{
			if (this.biomorphosis$controlled)
				biomorphosis$stopMovement(mob);
			this.biomorphosis$controlled = false;
			biomorphosis$restorePathCosts(mob);
			if (this.biomorphosis$floatingNavigation != null)
			{
				this.biomorphosis$floatingNavigation.setCanFloat(false);
				this.biomorphosis$floatingNavigation = null;
			}
			return;
		}

		LivingEntity target = order.attackTarget(level);
		if (target != null && !biomorphosis$canAttack(mob, target))
			target = null;
		double attackRange = this.biomorphosis$attacking && this.biomorphosis$combatUntil == 0 ? 20 : 16;
		if (target != null && mob.distanceToSqr(target) <= attackRange * attackRange)
		{
			this.biomorphosis$combatUntil = 0;
			biomorphosis$attack(mob, target);
			return;
		}

		LivingEntity attacker = biomorphosis$defenseTarget(level, mob);
		if (attacker != null)
		{
			biomorphosis$attack(mob, attacker);
			return;
		}
		biomorphosis$stopAttack(mob);

		if (!this.biomorphosis$controlled)
		{
			biomorphosis$resetAi(mob);
			this.biomorphosis$controlled = true;
		}

		boolean inWater = false;
		if (mob.getNavigation() instanceof GroundPathNavigation navigation)
		{
			if (this.biomorphosis$pathCosts == null)
				this.biomorphosis$pathCosts = SquadPathCosts.preferLand(mob);
			if (!navigation.canFloat())
			{
				navigation.setCanFloat(true);
				this.biomorphosis$floatingNavigation = navigation;
			}
			inWater = mob.isInWater();
		}

		Vec3 destination = switch (order.kind())
		{
			case MOVE -> Vec3.atBottomCenterOf(order.position());
			case ATTACK -> target == null ? null : target.position();
			case HOLD, FREE -> this.biomorphosis$origin;
			case FOLLOW -> SwarmOwnership.getOwner(mob).map(level :: getPlayerByUUID).
					filter(player -> player.isAlive() && !player.isSpectator()).map(player -> player.position()).orElse(null);
		};
		BlockPos formationSlot = !inWater && destination != null && BlockHelper.isBlockAvailable(level, BlockPos.containing(destination)) ?
				order.formationTarget(level, mob, destination) : null;
		if (destination != null && mob instanceof Ziris && order.travelling())
			destination = destination.add(0, 1.5, 0);

		if (destination == null || !BlockHelper.isBlockAvailable(level, BlockPos.containing(destination)))
			biomorphosis$stopMovement(mob);
		else
			biomorphosis$advance(level, mob, order, destination, formationSlot);

		if (inWater && Swim.shouldSwim(mob))
			mob.getJumpControl().jump();
		if (inWater || !mob.getNavigation().isDone())
			mob.getJumpControl().tick();
		callback.cancel();
	}

	@WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tick()V"))
	private boolean biomorphosis$tickGoals(GoalSelector selector)
	{
		return selector != this.targetSelector || !this.biomorphosis$attacking;
	}

	@WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tickRunningGoals(Z)V"))
	private boolean biomorphosis$tickRunningGoals(GoalSelector selector, boolean tickAll)
	{
		return selector != this.targetSelector || !this.biomorphosis$attacking;
	}

	@Unique
	private void biomorphosis$attack(Mob mob, LivingEntity target)
	{
		if (!this.biomorphosis$attacking)
		{
			biomorphosis$restorePathCosts(mob);
			biomorphosis$resetAi(mob);
			this.biomorphosis$controlled = false;
			this.biomorphosis$attacking = true;
		}
		if (mob.getTarget() == target)
			return;

		Brain<?> brain = mob.getBrain();
		if (mob instanceof Infestor && brain.getMemory(Registration.AIReg.INFESTOR_RETURN_POS.get()).isEmpty())
			brain.setMemory(Registration.AIReg.INFESTOR_RETURN_POS.get(), mob.blockPosition());
		if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED))
			brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
		else
			mob.setTarget(target);
	}

	@Unique
	private void biomorphosis$restorePathCosts(Mob mob)
	{
		if (this.biomorphosis$pathCosts != null)
		{
			this.biomorphosis$pathCosts.restore(mob);
			this.biomorphosis$pathCosts = null;
		}
	}

	@Unique
	private void biomorphosis$stopAttack(Mob mob)
	{
		if (!this.biomorphosis$attacking)
			return;

		this.biomorphosis$attacking = false;
		this.biomorphosis$controlled = true;
		this.biomorphosis$nextPath = mob.level().getGameTime();
		this.biomorphosis$pathTarget = null;
		mob.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
		biomorphosis$resetAi(mob);
	}

	@Unique
	private void biomorphosis$resetAi(Mob mob)
	{
		this.goalSelector.getAvailableGoals().stream().filter(WrappedGoal :: isRunning).forEach(WrappedGoal :: stop);
		this.targetSelector.getAvailableGoals().stream().filter(WrappedGoal :: isRunning).forEach(WrappedGoal :: stop);
		mob.setTarget(null);
		mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
		mob.getBrain().eraseMemory(MemoryModuleType.PATH);
		biomorphosis$stopMovement(mob);
	}

	@Unique
	private void biomorphosis$advance(ServerLevel level, Mob mob, SquadOrders.Order order, Vec3 destination,
									   @Nullable BlockPos formationSlot)
	{
		PathNavigation navigation = mob.getNavigation();
		long now = level.getGameTime();
		Path current = navigation.getPath();
		if (current != null && !current.isDone() && !BlockHelper.isBlockAvailable(level, current.getNextNodePos()))
			biomorphosis$stopMovement(mob);
		if (!navigation.isDone() && now >= this.biomorphosis$nextProgressCheck)
		{
			if (mob.distanceToSqr(this.biomorphosis$pathCheckpoint) < 0.25)
			{
				biomorphosis$stopMovement(mob);
				if (formationSlot != null && formationSlot.equals(this.biomorphosis$pathTarget))
					this.biomorphosis$ignoreFormationUntil = now + 40;
			}
			this.biomorphosis$pathCheckpoint = mob.position();
			this.biomorphosis$nextProgressCheck = now + 26;
		}

		if (now < this.biomorphosis$ignoreFormationUntil)
			formationSlot = null;
		Vec3 localGoal = formationSlot == null ? destination : Vec3.atBottomCenterOf(formationSlot);
		double arrival = formationSlot == null && order.kind() == SquadOrders.Kind.FOLLOW ? 3 : 0.85;
		if (mob.distanceToSqr(localGoal) <= arrival * arrival)
		{
			biomorphosis$stopMovement(mob);
			this.biomorphosis$pathTarget = null;
			this.biomorphosis$pathFailures = 0;
			return;
		}

		BlockPos destinationBlock = BlockPos.containing(destination);
		BlockPos goal = formationSlot == null ? destinationBlock : formationSlot;
		boolean targetMoved = this.biomorphosis$pathTarget == null || this.biomorphosis$pathTarget.distSqr(goal) >= 4;
		if (now >= this.biomorphosis$nextPath && (navigation.isDone() || targetMoved))
		{
			Path path = formationSlot == null ? null : navigation.createPath(formationSlot, 0);
			if (path == null || !biomorphosis$canUseFormationPath(mob, path, goal) || !biomorphosis$isLoadedPath(level, path))
			{
				if (formationSlot != null)
					this.biomorphosis$ignoreFormationUntil = now + 40;
				goal = destinationBlock;
				SquadOrders.RouteHint hint = order.travelling() ? order.routeHint(level, mob, goal) :
						new SquadOrders.RouteHint(goal, null);
				path = hint.leaderPath();
				if (path == null)
					path = navigation.createPath(hint.destination(), 0);
				if ((path == null || !path.canReach()) && !hint.destination().equals(goal))
					path = navigation.createPath(goal, 0);
			}

			this.biomorphosis$pathTarget = goal;
			boolean progressing = path != null && path.getNodeCount() > 1 &&
					biomorphosis$isLoadedPath(level, path) && navigation.moveTo(path, 1);
			if (progressing)
			{
				this.biomorphosis$pathFailures = 0;
				this.biomorphosis$pathCheckpoint = mob.position();
				this.biomorphosis$nextProgressCheck = now + 26;
			}
			else
				this.biomorphosis$pathFailures = Math.min(4, this.biomorphosis$pathFailures + 1);
			this.biomorphosis$nextPath = now + 18 + this.biomorphosis$pathFailures * 15 + Math.floorMod(mob.getId(), 7);
		}

		if (navigation.isDone())
			biomorphosis$stopMovement(mob);
		else
		{
			navigation.tick();
			mob.getMoveControl().tick();
		}
	}

	@Unique
	private static boolean biomorphosis$canUseFormationPath(Mob mob, Path path, BlockPos goal)
	{
		if (path.canReach())
			return true;
		double localRange = Math.max(6, mob.getAttributeValue(Attributes.FOLLOW_RANGE) * 0.8);
		double remaining = mob.blockPosition().distSqr(goal);
		return remaining > localRange * localRange && path.getNodeCount() > 1 &&
				path.getNodePos(path.getNodeCount() - 1).distSqr(goal) + 4 < remaining;
	}

	@Unique
	private static boolean biomorphosis$isLoadedPath(ServerLevel level, Path path)
	{
		for (int index = path.getNextNodeIndex(); index < path.getNodeCount(); index++)
			if (!BlockHelper.isBlockAvailable(level, path.getNodePos(index)))
				return false;
		return true;
	}

	@Unique
	private @Nullable LivingEntity biomorphosis$defenseTarget(ServerLevel level, Mob mob)
	{
		long now = level.getGameTime();
		LivingEntity attacker = mob.getLastHurtByMob();
		if (attacker != null && biomorphosis$canAttack(mob, attacker))
		{
			boolean defending = this.biomorphosis$combatUntil > now;
			double distance = mob.distanceToSqr(attacker);
			if ((!defending || mob.distanceToSqr(this.biomorphosis$combatOrigin) <= 144) && distance <= 144)
			{
				int hurtAt = mob.getLastHurtByMobTimestamp();
				if (hurtAt != this.biomorphosis$lastReaction && mob.tickCount - hurtAt <= 35)
				{
					this.biomorphosis$lastReaction = hurtAt;
					this.biomorphosis$combatUntil = now + 80;
					if (!defending)
						this.biomorphosis$combatOrigin = mob.position();
					return attacker;
				}
				if (defending)
					return attacker;
			}
		}
		this.biomorphosis$combatUntil = 0;
		return null;
	}

	@Unique
	private static boolean biomorphosis$canAttack(Mob mob, LivingEntity target)
	{
		return SwarmTargeting.isValidSwarmEnemy(mob, target) && mob.canAttack(target) && !mob.isAlliedTo(target);
	}

	@Unique
	private static void biomorphosis$stopMovement(Mob mob)
	{
		if (!mob.getNavigation().isDone())
			mob.getNavigation().stop();
		mob.setSpeed(0);
		mob.setXxa(0);
		mob.setYya(0);
		mob.setZza(0);
		mob.setJumping(false);
	}
}
