/**
 * @author ArcAnc
 * Created at: 26.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.larva;

import com.arcanc.biomorphosis.content.block.multiblock.MultiblockChamber;
import com.arcanc.biomorphosis.content.entity.SwarmOwnership;
import com.arcanc.biomorphosis.content.entity.squad.SwarmArmy;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CLarvaMorphView;
import com.arcanc.biomorphosis.content.registration.EntityReg;
import com.arcanc.biomorphosis.content.registration.RecipeReg;
import com.arcanc.biomorphosis.data.recipe.LarvaMorphRecipe;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.data.recipe.input.LarvaMorphRecipeInput;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import com.arcanc.biomorphosis.util.helper.MathHelper;
import com.arcanc.biomorphosis.util.helper.TagHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

final class LarvaGrowth
{
	private static final int HATCH_RETRY_INTERVAL = 20;
	private static final int HATCH_SEARCH_RADIUS = 4;
	private static final int[] HATCH_HEIGHT_OFFSETS = {0, 1, -1};

	private final BlockPos chamber;
	private final BlockPos anchor;
	private final List<ItemStack> deposits = new ArrayList<>();
	private @Nullable UUID feeder;
	private @Nullable Morph morph;
	private boolean needsReadinessUpdate;
	private int retryDelay;

	LarvaGrowth(BlockPos chamber, BlockPos anchor)
	{
		this.chamber = chamber.immutable();
		this.anchor = anchor.immutable();
	}

	BlockPos chamber()
	{
		return this.chamber;
	}

	BlockPos anchor()
	{
		return this.anchor;
	}

	void interact(Larva larva, ServerLevel level, Player player, ItemStack held)
	{
		if (held.isEmpty())
		{
			if (player instanceof ServerPlayer viewer)
				sendView(larva, viewer, 0, true);
			return;
		}
		if (this.morph != null)
		{
			if (this.morph.remainingTicks > 0)
				message(player, Database.GUI.LarvaMorph.MORPHING, MathHelper.ticksToSecondsCeil(this.morph.remainingTicks));
			else
				message(player, Database.GUI.LarvaMorph.WAITING);
			return;
		}
		if (!canPrepare(player))
		{
			message(player, Database.GUI.LarvaMorph.RESERVED);
			return;
		}
		if (player.isShiftKeyDown() && refund(larva, player))
			return;

		List<RecipeHolder<LarvaMorphRecipe>> recipes = recipes(level);
		int accepted = recipes.stream().
				filter(recipe -> recipe.value().isAvailable(level)).
				mapToInt(recipe -> recipe.value().acceptedCount(this.deposits, held)).
				max().orElse(0);
		if (accepted == 0)
		{
			message(player, Database.GUI.LarvaMorph.REJECTED);
			return;
		}

		this.deposits.add(held.split(accepted));
		this.feeder = player.getUUID();
		boolean ready = updateReadiness(larva, level, recipes);
		message(player, ready ? Database.GUI.LarvaMorph.READY : Database.GUI.LarvaMorph.FED, accepted);
	}

	private boolean canPrepare(Player player)
	{
		return this.feeder == null || this.feeder.equals(player.getUUID());
	}

	boolean refund(Larva larva, Player player)
	{
		if (this.morph != null || !canPrepare(player) || this.deposits.isEmpty())
			return false;

		List<ItemStack> returned = List.copyOf(this.deposits);
		this.deposits.clear();
		this.feeder = null;
		larva.setGrowthState(Larva.GrowthState.IDLE);
		returned.forEach(player.getInventory() :: placeItemBackInInventory);
		message(player, Database.GUI.LarvaMorph.REFUNDED);
		return true;
	}

	boolean startMorph(Larva larva, ServerLevel level, Player player, ResourceLocation recipeId)
	{
		if (this.morph != null || !canPrepare(player))
			return false;
		RecipeHolder<?> holder = level.getRecipeManager().byKey(recipeId).orElse(null);
		if (holder == null || !(holder.value() instanceof LarvaMorphRecipe recipe) ||
				!recipe.matches(new LarvaMorphRecipeInput(this.deposits), level))
			return false;
		SwarmArmy army = SwarmArmy.get(level);
		if (!army.canAcquire(level, player.getUUID(), recipe.result()))
		{
			SwarmArmy.Budget budget = army.budget(level, player.getUUID());
			message(player, Database.SquadControl.CONTROL_FULL, budget.used(), budget.limit());
			return false;
		}

		this.morph = new Morph(BuiltInRegistries.ENTITY_TYPE.getKey(recipe.result()), player.getUUID(), UUID.randomUUID(), recipe.duration());
		this.deposits.clear();
		this.feeder = null;
		larva.setGrowthState(Larva.GrowthState.MORPHING);
		message(player, Database.GUI.LarvaMorph.STARTED, recipe.result().getDescription());
		return true;
	}

	void sendView(Larva larva, ServerPlayer viewer, int requestedPage, boolean open)
	{
		ServerLevel level = viewer.serverLevel();
		if (this.morph != null)
		{
			Optional<S2CLarvaMorphView.RecipeView> recipe = BuiltInRegistries.ENTITY_TYPE.getOptional(this.morph.result).
					map(type -> new S2CLarvaMorphView.RecipeView(this.morph.result, type, MathHelper.ticksToSecondsCeil(this.morph.remainingTicks), List.of()));
			S2CLarvaMorphView.State state = S2CLarvaMorphView.State.BLOCKED;
			if (this.morph.remainingTicks > 0)
				state = S2CLarvaMorphView.State.MORPHING;
			else if (recipe.isPresent() && !SwarmArmy.get(level).canAcquire(level, this.morph.owner, recipe.get().result()))
				state = S2CLarvaMorphView.State.CONTROL_FULL;
			sendView(larva, viewer, open, 0, 0, state, false, recipe);
			return;
		}
		if (!canPrepare(viewer))
		{
			sendView(larva, viewer, open, 0, 0, S2CLarvaMorphView.State.LOCKED, false, Optional.empty());
			return;
		}

		List<RecipeHolder<LarvaMorphRecipe>> recipes = recipes(level);
		List<RecipeCandidate> candidates = new ArrayList<>();
		for (RecipeHolder<LarvaMorphRecipe> holder : recipes)
		{
			if (!holder.value().isAvailable(level))
				continue;
			holder.value().depositedAmounts(this.deposits).
					ifPresent(amounts -> candidates.add(new RecipeCandidate(holder, amounts)));
		}
		candidates.sort(Comparator.comparing(RecipeCandidate :: ready).reversed().
				thenComparing(candidate -> candidate.holder.id()));
		boolean refundable = !this.deposits.isEmpty();
		if (candidates.isEmpty())
		{
			sendView(larva, viewer, open, 0, 0, S2CLarvaMorphView.State.BROWSING, refundable, Optional.empty());
			return;
		}

		int pages = candidates.stream().mapToInt(RecipeCandidate :: pages).sum();
		int page = Math.clamp(requestedPage, 0, pages - 1);
		int candidatePage = page;
		int index = 0;
		while (candidatePage >= candidates.get(index).pages())
		{
			candidatePage -= candidates.get(index).pages();
			index++;
		}
		RecipeCandidate candidate = candidates.get(index);
		sendView(larva, viewer, open, page, pages,
				candidate.ready() ? S2CLarvaMorphView.State.READY : S2CLarvaMorphView.State.BROWSING,
				refundable, Optional.of(candidate.view(candidatePage)));
	}

	private void sendView(Larva larva, ServerPlayer viewer, boolean open, int page, int pages,
								 S2CLarvaMorphView.State state, boolean refundable, Optional<S2CLarvaMorphView.RecipeView> recipe)
	{
		ServerLevel level = viewer.serverLevel();
		BlockPos exit = null;
		if (recipe.isPresent() && BlockHelper.getLoadedBlockEntity(level, this.chamber) instanceof MultiblockChamber source)
			exit = findHatchPosition(larva, level, recipe.get().result(), source.hatchExclusionBounds(level));
		NetworkEngine.sendToPlayer(viewer, new S2CLarvaMorphView(larva.getId(), larva.getUUID(), open, page, pages, state,
				refundable, recipe, exit == null ? this.anchor : exit, exit != null));
	}

	private static List<RecipeHolder<LarvaMorphRecipe>> recipes(ServerLevel level)
	{
		return level.getRecipeManager().getAllRecipesFor(RecipeReg.LARVA_MORPH_RECIPE.getRecipeType().get());
	}

	private boolean updateReadiness(Larva larva, ServerLevel level, List<RecipeHolder<LarvaMorphRecipe>> recipes)
	{
		this.needsReadinessUpdate = false;
		LarvaMorphRecipeInput input = new LarvaMorphRecipeInput(this.deposits);
		boolean ready = recipes.stream().anyMatch(recipe -> recipe.value().matches(input, level));
		larva.setGrowthState(ready ? Larva.GrowthState.READY : Larva.GrowthState.FEEDING);
		return ready;
	}

	private record RecipeCandidate(RecipeHolder<LarvaMorphRecipe> holder, List<Integer> deposited)
	{
		private boolean ready()
		{
			List<IngredientWithSize> costs = this.holder.value().ingredients();
			for (int index = 0; index < costs.size(); index++)
				if (this.deposited.get(index) != costs.get(index).amount())
					return false;
			return true;
		}

		private int pages()
		{
			return Math.ceilDiv(this.deposited.size(), S2CLarvaMorphView.RecipeView.COSTS_PER_PAGE);
		}

		private S2CLarvaMorphView.RecipeView view(int page)
		{
			LarvaMorphRecipe recipe = this.holder.value();
			int first = page * S2CLarvaMorphView.RecipeView.COSTS_PER_PAGE;
			int count = Math.min(recipe.ingredients().size() - first, S2CLarvaMorphView.RecipeView.COSTS_PER_PAGE);
			List<S2CLarvaMorphView.Cost> costs = new ArrayList<>(count);
			for (int index = first; index < first + count; index++)
			{
				IngredientWithSize ingredient = recipe.ingredients().get(index);
				ItemStack[] examples = ingredient.ingredient().getItems();
				costs.add(new S2CLarvaMorphView.Cost(ingredient.amount(), this.deposited.get(index),
						Arrays.stream(examples).limit(S2CLarvaMorphView.Cost.MAX_EXAMPLES).
								map(stack -> stack.copyWithCount(1)).toList(), examples.length));
			}
			return new S2CLarvaMorphView.RecipeView(this.holder.id(), recipe.result(), MathHelper.ticksToSecondsCeil(recipe.duration()), List.copyOf(costs));
		}
	}

	void tick(Larva larva, ServerLevel level, MultiblockChamber source)
	{
		if (this.morph == null)
		{
			if (this.needsReadinessUpdate)
				updateReadiness(larva, level, recipes(level));
			return;
		}

		if (this.morph.remainingTicks > 0 && --this.morph.remainingTicks > 0)
			return;
		if (this.retryDelay > 0 && --this.retryDelay > 0)
			return;

		this.retryDelay = HATCH_RETRY_INTERVAL;
		hatch(larva, level, this.morph, source.hatchExclusionBounds(level));
	}

	private void hatch(Larva larva, ServerLevel level, Morph morph, AABB chamberBounds)
	{
		EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(morph.result).orElse(null);
		if (type == null)
			return;
		// The planned UUID is saved before any hatch attempt and reused through retries.
		if (level.getEntity(morph.entityId) instanceof Mob existing &&
				existing.getType() == type && SwarmOwnership.isOwnedBy(existing, morph.owner))
		{
			larva.discard();
			return;
		}

		if (!SwarmArmy.get(level).canAcquire(level, morph.owner, type))
			return;
		BlockPos exit = findHatchPosition(larva, level, type, chamberBounds);
		if (exit == null ||
				!(type.create(level, null, exit, MobSpawnType.MOB_SUMMONED, false, false) instanceof Mob adult) ||
				!canHatchAt(larva, level, adult.getBoundingBox(), chamberBounds))
			return;

		adult.setUUID(morph.entityId);
		if (SwarmOwnership.assignOwner(adult, morph.owner) && level.addFreshEntity(adult))
			larva.discard();
	}

	private @Nullable BlockPos findHatchPosition(Larva larva, ServerLevel level, EntityType<?> type, AABB chamberBounds)
	{
		for (BlockPos horizontal : BlockPos.spiralAround(this.anchor, HATCH_SEARCH_RADIUS, Direction.EAST, Direction.SOUTH))
			for (int height : HATCH_HEIGHT_OFFSETS)
			{
				BlockPos pos = horizontal.above(height);
				BlockPos floor = pos.below();
				if (level.areEntitiesLoaded(ChunkPos.asLong(pos)) && BlockHelper.isBlockAvailable(level, floor) &&
						level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP) &&
						canHatchAt(larva, level, type.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(pos)), chamberBounds))
					return pos.immutable();
			}
		return null;
	}

	private static boolean canHatchAt(Larva larva, ServerLevel level, AABB bounds, AABB chamberBounds)
	{
		return !bounds.intersects(chamberBounds) &&
				BlockHelper.canFitMob(level, larva, bounds, entity -> !(entity instanceof Larva));
	}

	private static void message(Player player, String key, Object... args)
	{
		player.displayClientMessage(Component.translatable(key, args), true);
	}

	CompoundTag save(HolderLookup.Provider registries)
	{
		CompoundTag tag = new CompoundTag();
		TagHelper.writeBlockPos(this.chamber, tag, "chamber");
		TagHelper.writeBlockPos(this.anchor, tag, "anchor");
		if (this.feeder != null)
			tag.putUUID("feeder", this.feeder);

		ListTag items = new ListTag();
		for (ItemStack stack : this.deposits)
			items.add(stack.save(registries));
		tag.put("deposits", items);

		if (this.morph != null)
		{
			CompoundTag process = new CompoundTag();
			process.putString("result", this.morph.result.toString());
			process.putUUID("owner", this.morph.owner);
			process.putUUID("entity", this.morph.entityId);
			process.putInt("remaining", this.morph.remainingTicks);
			tag.put("morph", process);
		}
		return tag;
	}

	static LarvaGrowth load(Larva larva, CompoundTag tag, HolderLookup.Provider registries)
	{
		LarvaGrowth growth = new LarvaGrowth(TagHelper.readBlockPos(tag, "chamber"), TagHelper.readBlockPos(tag, "anchor"));
		if (tag.hasUUID("feeder"))
			growth.feeder = tag.getUUID("feeder");
		for (Tag item : tag.getList("deposits", Tag.TAG_COMPOUND))
			ItemStack.parse(registries, item).ifPresent(growth.deposits :: add);

		growth.needsReadinessUpdate = !growth.deposits.isEmpty();
		CompoundTag process = tag.getCompound("morph");
		ResourceLocation result = ResourceLocation.tryParse(process.getString("result"));
		if (result != null && !result.equals(EntityType.getKey(EntityReg.MOB_QUEEN_GUARD.getEntityHolder().get())) &&
				process.hasUUID("owner") && process.hasUUID("entity"))
			growth.morph = new Morph(result, process.getUUID("owner"), process.getUUID("entity"), Math.max(0, process.getInt("remaining")));
		larva.setGrowthState(growth.morph != null ? Larva.GrowthState.MORPHING :
				(growth.deposits.isEmpty() ? Larva.GrowthState.IDLE : Larva.GrowthState.FEEDING));
		return growth;
	}

	private static final class Morph
	{
		private final ResourceLocation result;
		private final UUID owner;
		private final UUID entityId;
		private int remainingTicks;

		private Morph(ResourceLocation result, UUID owner, UUID entityId, int remainingTicks)
		{
			this.result = result;
			this.owner = owner;
			this.entityId = entityId;
			this.remainingTicks = remainingTicks;
		}
	}
}
