/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.squad;

import com.arcanc.biomorphosis.content.ability.MobAbilityCaster;
import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.content.entity.ai.targeting.SwarmTargeting;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.*;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class SquadOrders
{
	private static final Map<MinecraftServer, SquadOrders> SERVERS = new WeakHashMap<>();
	private static final int MOVE_RANGE = 40;

	private final Map<UUID, Integer> selected = new HashMap<>();
	private final Map<Squad, Order> orders = new HashMap<>();

	private SquadOrders()
	{
	}

	public static SquadOrders get(ServerLevel level)
	{
		return SERVERS.computeIfAbsent(level.getServer(), server -> new SquadOrders());
	}

	public static void clear(MinecraftServer server)
	{
		SERVERS.remove(server);
	}

	public int selected(ServerPlayer player)
	{
		UUID owner = player.getUUID();
		ServerLevel level = player.serverLevel();
		Map<Integer, Integer> counts = SwarmSquads.get(level).counts(level, owner);
		int slot = this.selected.getOrDefault(owner, 0);
		return counts.containsKey(slot) ? slot : counts.keySet().stream().mapToInt(Integer :: intValue).min().orElse(0);
	}

	public void select(ServerPlayer player, int slot)
	{
		if (SwarmSquads.get(player.serverLevel()).exists(player.getUUID(), slot))
			this.selected.put(player.getUUID(), slot);
	}

	public void forget(UUID owner, int slot)
	{
		this.orders.remove(new Squad(owner, slot));
	}

	public Kind current(ServerLevel level, UUID owner, int slot)
	{
		Order order = currentOrder(level, owner, slot);
		return order == null ? Kind.FREE : order.kind();
	}

	private @Nullable Order currentOrder(ServerLevel level, UUID owner, int slot)
	{
		Squad squad = new Squad(owner, slot);
		Order order = this.orders.get(squad);
		if (order == null || order.kind() != Kind.ATTACK)
			return order;

		MinecraftServer server = level.getServer();
		ServerLevel targetLevel = server.getLevel(order.dimension());
		LivingEntity target = targetLevel == null ? null : order.attackTarget(targetLevel);
		ServerPlayer commander = server.getPlayerList().getPlayer(owner);
		if (canOrderAttack(owner, commander, target))
			return order;

		Order hold = new Order(Kind.HOLD, order.dimension(), order.position(), owner, slot, order.facing, null);
		this.orders.put(squad, hold);
		return hold;
	}

	public static boolean holdingTool(ServerPlayer player)
	{
		return player.isAlive() && !player.isSpectator() &&
				(player.getMainHandItem().is(Registration.ItemReg.SQUAD_COMMANDER.get()) ||
						player.getOffhandItem().is(Registration.ItemReg.SQUAD_COMMANDER.get()));
	}

	public boolean issue(ServerPlayer player, Kind kind)
	{
		if (!holdingTool(player))
			return false;
		ServerLevel level = player.serverLevel();
		UUID owner = player.getUUID();
		int slot = selected(player);
		int count = SwarmSquads.get(level).counts(level, owner).getOrDefault(slot, 0);
		if (count == 0)
		{
			player.displayClientMessage(Component.translatable(Database.SquadControl.EMPTY), true);
			return false;
		}

		BlockPos position = player.blockPosition();
		UUID attackTarget = null;
		if (kind == Kind.MOVE)
		{
			Vec3 eye = player.getEyePosition();
			Vec3 end = eye.add(player.getLookAngle().scale(MOVE_RANGE));
			BlockHitResult block = BlockHelper.clipLoadedBlocks(level,
					new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
			if (block.getType() != HitResult.Type.BLOCK)
			{
				player.displayClientMessage(Component.translatable(Database.SquadControl.NO_TARGET), true);
				return false;
			}
			position = block.getBlockPos().relative(block.getDirection()).immutable();
			if (!level.getWorldBorder().isWithinBounds(position) || level.isOutsideBuildHeight(position) || !level.hasChunkAt(position))
				return false;
			mark(level, player, position);
		}
		else if (kind == Kind.ATTACK)
		{
			LivingEntity target = findAttackTarget(player);
			if (target == null || !canOrderAttack(owner, player, target))
			{
				player.displayClientMessage(Component.translatable(Database.SquadControl.NO_ATTACK_TARGET), true);
				return false;
			}
			attackTarget = target.getUUID();
			position = target.blockPosition();
		}
		this.orders.put(new Squad(owner, slot), new Order(kind, level.dimension(), position, owner, slot,
				Vec3.directionFromRotation(0, player.getYRot()), attackTarget));
		player.displayClientMessage(Component.translatable(Database.SquadControl.STATUS, slot, count, kind.label()), true);
		return true;
	}

	private static @Nullable LivingEntity findAttackTarget(ServerPlayer player)
	{
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getLookAngle().scale(MOVE_RANGE));
		Vec3 limit = BlockHelper.clipLoadedBlocks(player.serverLevel(),
				new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player)).getLocation();
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, limit, new AABB(eye, limit).inflate(1),
				entity -> entity.isPickable() && !entity.isSpectator(), eye.distanceToSqr(limit));
		return hit != null && hit.getEntity() instanceof LivingEntity target ? target : null;
	}

	private static boolean canOrderAttack(UUID owner, @Nullable ServerPlayer commander, @Nullable LivingEntity target)
	{
		return target != null && SwarmTargeting.isValidSwarmEnemy(commander, target) && !target.isInvulnerable() &&
				!owner.equals(target.getUUID()) && !SwarmOwnership.isOwnedBy(target, owner) &&
				(!(target instanceof Player player) || commander != null && commander.canHarmPlayer(player));
	}

	public int activateAbilities(ServerPlayer player, int slot)
	{
		if (!holdingTool(player) || selected(player) != slot)
			return 0;

		ServerLevel level = player.serverLevel();
		UUID owner = player.getUUID();
		int cast = 0;
		for (UUID member : SwarmSquads.get(level).members(owner, slot))
		{
			if (!(level.getEntity(member) instanceof Mob mob) || !mob.isAlive() ||
					player.distanceToSqr(mob) > MOVE_RANGE * MOVE_RANGE || !SwarmOwnership.isOwnedBy(mob, owner))
				continue;
			if (MobAbilityCaster.tryCastCommanded(mob))
				cast++;
		}
		player.displayClientMessage(cast == 0 ? Component.translatable(Database.SquadControl.NO_ABILITY_READY) :
				Component.translatable(Database.SquadControl.ABILITIES_CAST, slot, cast), true);
		return cast;
	}

	private static void mark(ServerLevel level, ServerPlayer player, BlockPos pos)
	{
		for (int x = -1; x <= 1; x++)
			for (int z = -1; z <= 1; z++)
				if (x != 0 || z != 0)
					level.sendParticles(player, ParticleTypes.HAPPY_VILLAGER, false,
							pos.getX() + 0.5 + x * 0.4, pos.getY() + 0.12, pos.getZ() + 0.5 + z * 0.4,
							3, 0.025, 0.025, 0.025, 0);
	}

	public static @Nullable Order resolve(ServerLevel level, Mob mob)
	{
		SquadOrders state = SERVERS.get(level.getServer());
		if (state == null || state.orders.isEmpty())
			return null;
		UUID owner = SwarmOwnership.getOwner(mob).orElse(null);
		if (owner == null)
			return null;
		int slot = SwarmSquads.get(level).slotOf(owner, mob.getUUID());
		return slot == 0 ? null : state.currentOrder(level, owner, slot);
	}

	public enum Kind
	{
		MOVE(Database.SquadControl.MOVE),
		FOLLOW(Database.SquadControl.FOLLOW),
		HOLD(Database.SquadControl.HOLD),
		FREE(Database.SquadControl.FREE),
		ATTACK(Database.SquadControl.ATTACK);

		private final String translation;

		Kind(String translation)
		{
			this.translation = translation;
		}

		public Component label()
		{
			return Component.translatable(this.translation);
		}
	}

	private record Squad(UUID owner, int slot)
	{
	}

	public static final class Order
	{
		private final Kind kind;
		private final ResourceKey<Level> dimension;
		private final BlockPos position;
		private final Vec3 facing;
		private final @Nullable UUID attackTarget;
		private final SquadRoutes routes;
		private final SquadFormationPlan formation;

		private Order(Kind kind, ResourceKey<Level> dimension, BlockPos position, UUID owner, int slot, Vec3 facing,
					  @Nullable UUID attackTarget)
		{
			this.kind = kind;
			this.dimension = dimension;
			this.position = position;
			this.facing = facing;
			this.attackTarget = attackTarget;
			this.routes = new SquadRoutes(owner, slot);
			this.formation = new SquadFormationPlan(owner, slot, kind, routes, facing);
		}

		public Kind kind()
		{
			return this.kind;
		}

		public ResourceKey<Level> dimension()
		{
			return this.dimension;
		}

		public BlockPos position()
		{
			return this.position;
		}

		public @Nullable LivingEntity attackTarget(ServerLevel level)
		{
			return this.attackTarget != null && level.dimension().equals(this.dimension) &&
					level.getEntity(this.attackTarget) instanceof LivingEntity target ? target : null;
		}

		public RouteHint routeHint(ServerLevel level, Mob member, BlockPos destination)
		{
			return this.routes.hint(level, member, destination);
		}

		public @Nullable BlockPos formationTarget(ServerLevel level, Mob member, Vec3 destination)
		{
			return this.formation.target(level, member, destination);
		}

		public boolean travelling()
		{
			return this.kind == Kind.MOVE || this.kind == Kind.FOLLOW || this.kind == Kind.ATTACK;
		}
	}

	public record RouteHint(BlockPos destination, @Nullable Path leaderPath)
	{
	}
}
