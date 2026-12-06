/**
 * @author ArcAnc
 * Created at: 28.05.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.multiblock;

import com.arcanc.biomorphosis.content.block.BlockInterfaces;
import com.arcanc.biomorphosis.content.block.multiblock.base.MultiblockPartBlock;
import com.arcanc.biomorphosis.content.block.multiblock.base.MultiblockState;
import com.arcanc.biomorphosis.content.block.multiblock.base.type.StaticMultiblockPart;
import com.arcanc.biomorphosis.content.entity.larva.Larva;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.data.recipe.ChamberRecipe;
import com.arcanc.biomorphosis.data.recipe.ingredient.IngredientWithSize;
import com.arcanc.biomorphosis.data.recipe.input.ChamberRecipeInput;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import com.arcanc.biomorphosis.util.inventory.BasicSidedStorage;
import com.arcanc.biomorphosis.util.inventory.item.ItemStackHolder;
import com.arcanc.biomorphosis.util.inventory.item.ItemStackSidedStorage;
import com.arcanc.pulselib.content.animatable.AnimManagerKey;
import com.arcanc.pulselib.content.animatable.ControllerState;
import com.arcanc.pulselib.content.animatable.PAnimatable;
import com.arcanc.pulselib.content.animatable.PAnimationManager;
import com.arcanc.pulselib.content.model.animation.PRawAnimation;
import com.arcanc.pulselib.util.helpers.PLibHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class MultiblockChamber extends StaticMultiblockPart implements PAnimatable<MultiblockChamber>, BlockInterfaces.IInteractionObject<MultiblockChamber>
{
    public static final int MAX_SLOT_AMOUNT = 12;

	private static final int LARVA_SPAWN_INTERVAL = 600;
	private static final int MAX_BROOD = 3;
	private static final int LARVA_SPAWN_RADIUS = 3;

	// Anchors stay in the master's chunk so UUIDs can be checked after its entity data has loaded.
	private final Set<UUID> brood = new HashSet<>();
	private int larvaSpawnTicks;

    private final PAnimationManager<MultiblockChamber> manager = PLibHelper.createManager(this);
    private final PRawAnimation IDLE = PRawAnimation.begin().thenLoop("idle").build();
    
    private final ItemStackSidedStorage itemHandler;
    private boolean canWork = false;
    private int workedTime;
    private int maxWorkedTime = 0;

    private final RecipeManager.CachedCheck<ChamberRecipeInput, ChamberRecipe> quickCheck;

    public MultiblockChamber(BlockPos pos, BlockState blockState)
    {
        super(Registration.BETypeReg.BE_MULTIBLOCK_CHAMBER.get(), pos, blockState);

        this.quickCheck = RecipeManager.createCheck(Registration.RecipeReg.CHAMBER_RECIPE.getRecipeType().get());

        this.itemHandler = new ItemStackSidedStorage().
                addHolder(ItemStackHolder.newBuilder().
                                setCallback(holder -> this.markDirty()).
                                setValidator(stack -> false).
                                setCapacity(64).
                                build(),
                        BasicSidedStorage.FaceMode.OUTPUT);
        for (int q = 0; q < MAX_SLOT_AMOUNT; q++)
            this.itemHandler.addHolder(ItemStackHolder.newBuilder().
                            setCallback(holder -> this.markDirty()).
                            setValidator(stack -> true).
                            setCapacity(64).
                            build(),
                    BasicSidedStorage.FaceMode.ALL);
    }

    public void tryStart()
    {
		if (this.canWork)
            return;

        this.canWork = true;
        this.workedTime = 0;
        this.maxWorkedTime = 0;
    }

    public boolean isCanWork()
    {
        return this.canWork;
    }

    public int getMaxWorkedTime()
    {
        return this.maxWorkedTime;
    }

    public int getWorkedTime()
    {
        return this.workedTime;
    }

	@Override
	public void tickServer()
	{
		// A Chamber can straddle a chunk boundary. Delay structure validation while its parts are unloaded.
		if (this.level != null && isMaster() &&
				!this.level.hasChunksAt(getBlockPos().offset(-1, 0, -1), getBlockPos().offset(1, 0, 1)))
			return;
		super.tickServer();
	}

	@Override
	protected void multiblockServerTick()
	{
		if (!(getLevel() instanceof ServerLevel level) || !isMaster())
			return;
		if (getBlockState().getValue(MultiblockPartBlock.STATE) == MultiblockState.FORMED)
			tickBrood(level);
		if (!this.canWork)
			return;

		List<ItemStack> input = findInput();

		int lastWorkedTime = this.workedTime;
		this.canWork = this.quickCheck.getRecipeFor(new ChamberRecipeInput(input), level).
				map(holder ->
				{
					this.workedTime++;
					this.maxWorkedTime = holder.value().getResources().time();
					return tryCraft(holder.value());
				}).
				orElseGet(() ->
				{
					this.workedTime = 0;
					this.maxWorkedTime = 0;
					return false;
				});

		if (lastWorkedTime != this.workedTime)
			this.markDirty();
	}

	private void tickBrood(ServerLevel level)
	{
		long chunk = ChunkPos.asLong(getBlockPos());
		if (!level.areEntitiesLoaded(chunk) || !level.isPositionEntityTicking(getBlockPos()))
			return;

		level.getChunkAt(getBlockPos()).setUnsaved(true);
		if (++this.larvaSpawnTicks < LARVA_SPAWN_INTERVAL)
			return;
		this.larvaSpawnTicks = 0;

		this.brood.removeIf(id -> !(level.getEntity(id) instanceof Larva larva && larva.isFromChamber(getBlockPos())));
		if (this.brood.size() < MAX_BROOD)
			trySpawnLarva(level, chunk);
	}

	private void trySpawnLarva(ServerLevel level, long chunk)
	{
		EntityType<Larva> type = Registration.EntityReg.MOB_LARVA.getEntityHolder().get();
		BlockPos origin = getBlockPos();
		Set<BlockPos> occupiedAnchors = new HashSet<>();
		for (UUID id : this.brood)
			if (level.getEntity(id) instanceof Larva larva)
				larva.getChamberAnchor().ifPresent(occupiedAnchors :: add);

		for (BlockPos candidate : BlockPos.spiralAround(origin, LARVA_SPAWN_RADIUS, Direction.EAST, Direction.SOUTH))
		{
			if (Math.max(Math.abs(candidate.getX() - origin.getX()), Math.abs(candidate.getZ() - origin.getZ())) < 2 ||
					ChunkPos.asLong(candidate) != chunk ||
					occupiedAnchors.contains(candidate) ||
					!level.getBlockState(candidate.below()).isFaceSturdy(level, candidate.below(), Direction.UP))
				continue;

			Vec3 center = Vec3.atBottomCenterOf(candidate);
			if (!BlockHelper.canFitMob(level, null, type.getDimensions().makeBoundingBox(center)))
				continue;

			Larva larva = type.create(level, null, candidate, MobSpawnType.MOB_SUMMONED, false, false);
			if (larva == null)
				return;
			larva.initializeGrowth(origin, candidate);
			if (level.addFreshEntity(larva))
				this.brood.add(larva.getUUID());
			return;
		}
	}

	public void releaseLarva(UUID id)
	{
		if (this.brood.remove(id) && this.level instanceof ServerLevel serverLevel)
			serverLevel.getChunkAt(getBlockPos()).setUnsaved(true);
	}

	public boolean hasBroodMember(UUID id)
	{
		return isMaster() && getBlockState().getValue(MultiblockPartBlock.STATE) == MultiblockState.FORMED && this.brood.contains(id);
	}

	public AABB hatchExclusionBounds(ServerLevel level)
	{
		AABB bounds = new AABB(getBlockPos());
		if (this.definition != null)
			for (BlockPos part : this.definition.getStructure(level, getBlockPos()).getParts().keySet())
				bounds = bounds.minmax(new AABB(getBlockPos().offset(part)));
		return bounds;
	}

	@Override
	public void onDisassemble()
	{
		if (this.level instanceof ServerLevel serverLevel)
		{
			if (isMaster())
				killBrood(serverLevel);
			else
				getMasterPos().ifPresent(pos ->
				{
					if (BlockHelper.getLoadedBlockEntity(serverLevel, pos) instanceof MultiblockChamber master)
						master.killBrood(serverLevel);
				});
		}
		super.onDisassemble();
	}

	private void killBrood(ServerLevel level)
	{
		if (this.brood.isEmpty())
			return;
		List<UUID> ids = List.copyOf(this.brood);
		this.brood.clear();
		level.getChunkAt(getBlockPos()).setUnsaved(true);
		for (UUID id : ids)
			if (level.getEntity(id) instanceof Larva larva && larva.isAlive() && larva.isFromChamber(getBlockPos()))
				larva.kill();
	}

    private boolean tryCraft(ChamberRecipe recipe)
    {
        ItemStack resultStack = this.itemHandler.getStackInSlot(0);
        if (!   (resultStack.isEmpty() ||
                (ItemStack.isSameItemSameComponents(recipe.result(), resultStack) &&
                        resultStack.isStackable() &&
                        resultStack.getCount() <= recipe.result().getCount() + resultStack.getMaxStackSize())))
        {
            this.workedTime = 0;
            this.maxWorkedTime = 0;
            return false;
        }


        if (this.workedTime < recipe.getResources().time())
            return true;
        else
        {
            List<ItemStack> available = findInput();

            for (IngredientWithSize needed : recipe.input())
            {
                int remaining = needed.amount();

                for (ItemStack stack : available)
                {
                    if (needed.ingredient().test(stack) && stack.getCount() > 0)
                    {
                        int used = Math.min(remaining, stack.getCount());
                        stack.shrink(used);
                        remaining -= used;

                        if (remaining <= 0)
                            break;
                    }
                }
            }

            if (resultStack.isEmpty())
                this.itemHandler.getHolderAt(null, 0).ifPresent(holder -> holder.setStack(recipe.result().copy()));
            else
                this.itemHandler.getHolderAt(null, 0).ifPresent(holder -> holder.setStack(recipe.result().copyWithCount(recipe.result().getCount() + holder.getStackSize())));
            this.workedTime = 0;
            this.maxWorkedTime = 0;
            return false;
        }
    }

    private List<ItemStack> findInput()
    {
        List<ItemStack> items = new ArrayList<>();

        for (int q = 0; q < MAX_SLOT_AMOUNT; q++)
            items.add(this.itemHandler.getStackInSlot(q + 1));
        return items;
    }


    @Override
    protected void firstTick()
    { }

	@Override
	public void writeCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		super.writeCustomTag(tag, registries, descrPacket);
		if (!this.isMaster())
			return;
		tag.put(Database.Capabilities.Items.HANDLER, this.itemHandler.serializeNBT(registries));
		tag.putBoolean("can_work", this.canWork);
		tag.putInt("worked_time", this.workedTime);
		tag.putInt("max_worked_time", this.maxWorkedTime);
		if (!descrPacket)
		{
			tag.putInt("larva_spawn_ticks", this.larvaSpawnTicks);
			ListTag slots = new ListTag();
			for (UUID id : this.brood)
			{
				CompoundTag slot = new CompoundTag();
				slot.putUUID("id", id);
				slots.add(slot);
			}
			tag.put("brood", slots);
		}
	}

	@Override
	public void readCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		super.readCustomTag(tag, registries, descrPacket);
		if (!this.isMaster())
			return;
		this.itemHandler.deserializeNBT(registries, tag.getCompound(Database.Capabilities.Items.HANDLER));
		this.canWork = tag.getBoolean("can_work");
		this.workedTime = tag.getInt("worked_time");
		this.maxWorkedTime = tag.getInt("max_worked_time");
		if (!descrPacket)
		{
			this.larvaSpawnTicks = Math.clamp(tag.getInt("larva_spawn_ticks"), 0, LARVA_SPAWN_INTERVAL - 1);
			this.brood.clear();
			for (Tag slot : tag.getList("brood", Tag.TAG_COMPOUND))
				if (slot instanceof CompoundTag entry && entry.hasUUID("id"))
					this.brood.add(entry.getUUID("id"));
		}
	}
    
    @Override
    public void registerAnimationControllers(PAnimationManager.PAnimationRegistrar<MultiblockChamber> registrar)
    {
        registrar.add(() -> state ->
        {
            if (!isMaster())
                return ControllerState.STOP;
            if (getBlockState().getValue(MultiblockPartBlock.STATE) == MultiblockState.FORMED)
            {
                state.controller().play(IDLE);
                return ControllerState.PLAY;
            }
            return ControllerState.STOP;
        });
    }
    
    @Override
    public PAnimationManager<MultiblockChamber> getAnimationManager(AnimManagerKey key)
    {
        return this.manager;
    }
    
    public static @Nullable ItemStackSidedStorage getItemHandler(MultiblockChamber be, Direction ctx)
    {
        return be.isMaster() ? be.itemHandler : be.getMasterPos().
                flatMap(pos -> BlockHelper.
                        castTileEntity(be.getLevel(), pos, MultiblockChamber.class).
                        map(master -> master.itemHandler)).
                orElse(null);
    }

    @Override
    public @Nullable MultiblockChamber getGuiMaster()
    {
        return isMaster() ? this : getMasterPos().flatMap(pos ->
                BlockHelper.castTileEntity(getLevel(), pos, MultiblockChamber.class)).
                orElse(null);
    }

    @Override
    public Registration.MenuTypeReg.ArgContainer<? super MultiblockChamber, ?> getContainerType()
    {
        return Registration.MenuTypeReg.CHAMBER;
    }

    @Override
    public boolean canUseGui(Player player)
    {
        return getMasterPos().map(pos -> player.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) <= 64).orElse(false);
    }
}
