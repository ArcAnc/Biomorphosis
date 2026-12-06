/**
 * @author ArcAnc
 * Created at: 15.01.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.multiblock;


import com.arcanc.biomorphosis.content.block.BlockInterfaces;
import com.arcanc.biomorphosis.content.block.multiblock.base.MultiblockPartBlock;
import com.arcanc.biomorphosis.content.block.multiblock.base.MultiblockState;
import com.arcanc.biomorphosis.content.block.multiblock.base.type.StaticMultiblockPart;
import com.arcanc.biomorphosis.content.gui.container_menu.ChrysalisMenu;
import com.arcanc.biomorphosis.content.mutations.*;
import com.arcanc.biomorphosis.content.mutations.types.WingsEffectType;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.S2CGenomeSync;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.BlockHelper;
import com.arcanc.biomorphosis.util.helper.DamageHelper;
import com.arcanc.biomorphosis.util.helper.GenomeHelper;
import com.arcanc.biomorphosis.util.inventory.BasicSidedStorage;
import com.arcanc.biomorphosis.util.inventory.fluid.FluidSidedStorage;
import com.arcanc.biomorphosis.util.inventory.fluid.FluidStackHolder;
import com.arcanc.pulselib.content.animatable.AnimManagerKey;
import com.arcanc.pulselib.content.animatable.ControllerState;
import com.arcanc.pulselib.content.animatable.PAnimatable;
import com.arcanc.pulselib.content.animatable.PAnimationManager;
import com.arcanc.pulselib.content.model.animation.PRawAnimation;
import com.arcanc.pulselib.util.helpers.PLibHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public class MultiblockChrysalis extends StaticMultiblockPart implements PAnimatable<MultiblockChrysalis>, BlockInterfaces.IInteractionObject<MultiblockChrysalis>
{
	private static final PRawAnimation WAVE_ANIMATION = PRawAnimation.begin().thenPlay("wave").build();
	private static final int MIN_ANIM_PERIOD = 4 * 20;
	private static final int MAX_ANIM_PERIOD = 10 * 20;

	public enum ArmorAction
	{
		EQUIP,
		UNEQUIP
	}
	
	private final PAnimationManager<MultiblockChrysalis> manager = PLibHelper.createManager(this);
	
	private final ServerBossEvent progressBar = new ServerBossEvent(
			Component.translatable(Database.GUI.Chrysalis.PROGRESS_BAR, 0),
			BossEvent.BossBarColor.GREEN,
			BossEvent.BossBarOverlay.PROGRESS);
	private final FluidSidedStorage fluidHandler;
	
	@Nullable
	private UUID playerUUID = null;
	@Nullable
	private GenomeInstance toGenome = null;
	@Nullable
	private GenomeInstance fromGenome = null;
	private int timer = -1;
	private int mutationTime = -1;
	
	private int animationTimer = -1;
	private int currentAnimationPeriod = -1;
	
	public MultiblockChrysalis(BlockPos pos, BlockState blockState)
	{
		super(Registration.BETypeReg.BE_MULTIBLOCK_CHRYSALIS.get(), pos, blockState);
		this.fluidHandler = new FluidSidedStorage().
				addHolder(FluidStackHolder.newBuilder().
						setCallback(hold -> this.markDirty()).
						setValidator(stack -> stack.is(Registration.FluidReg.BIOMASS.type().get())).
						setCapacity(10000).
						build(),
				BasicSidedStorage.FaceMode.ALL).
				addHolder(FluidStackHolder.newBuilder().
						setCallback(hold -> this.markDirty()).
						setValidator(stack -> stack.is(Registration.FluidReg.ACID.type().get())).
						setCapacity(5000).
						build(),
				BasicSidedStorage.FaceMode.ALL).
				addHolder(FluidStackHolder.newBuilder().
						setCallback(hold -> this.markDirty()).
						setValidator(stack -> stack.is(Registration.FluidReg.ADRENALINE.type().get())).
						setCapacity(5000).
						build(),
				BasicSidedStorage.FaceMode.ALL);
	}
	
	@Override
	protected void multiblockServerTick()
	{
		Level level = getLevel();
		if (!(level instanceof ServerLevel serverLevel))
			return;
		
		if (!this.isMaster())
			return;
		
		if (this.animationTimer-- <= 0)
			this.updateAnimationPeriod(serverLevel);
		
		if (this.timer < 0)
			return;
		
		ServerPlayer serverPlayer = serverLevel.getServer().getPlayerList().getPlayer(this.playerUUID);
		
		if (serverPlayer == null)
			return;

		if (!serverPlayer.isAlive() || serverPlayer.level() != serverLevel)
		{
			reset(serverPlayer);
			return;
		}

		keepPlayerInside(serverPlayer);
		this.timer--;
		if (this.timer <= 0)
		{
			completeMutation(serverPlayer);
			return;
		}

		updateProgressBar(serverPlayer);
		setChanged();
	}

	private void updateProgressBar(ServerPlayer player)
	{
		float progress = 1f - ((float) this.timer / this.mutationTime);
		this.progressBar.setName(Component.translatable(Database.GUI.Chrysalis.PROGRESS_BAR, String.format("%.1f", progress * 100)));
		this.progressBar.setProgress(progress);
		this.progressBar.addPlayer(player);
	}
	
	private void completeMutation(ServerPlayer serverPlayer)
	{
		if (GenomeHelper.calculateStability(this.toGenome, this.getLevel()) < 0)
		{
			this.toGenome = GenomeInstance.empty();
			serverPlayer.setData(Registration.DataAttachmentsReg.GENOME.get(), this.toGenome);
			NetworkEngine.sendToPlayer(serverPlayer, new S2CGenomeSync(serverPlayer.getUUID(), this.toGenome));
			if (serverPlayer instanceof GenomeEffectsHolder holder)
				holder.biomorphosis$rebuildEffects();
			GenomeHandler.syncGenomeEffects(serverPlayer, serverPlayer);
			reset(serverPlayer);
			DamageHelper.mutationDamage(Integer.MAX_VALUE, serverPlayer);
			return;
		}
		serverPlayer.setData(Registration.DataAttachmentsReg.GENOME.get(), this.toGenome);
		NetworkEngine.sendToPlayer(serverPlayer, new S2CGenomeSync(serverPlayer.getUUID(), this.toGenome));
		
		Vec3 exit = getExitPosition();
		serverPlayer.teleportTo(exit.x, exit.y, exit.z);
		if (serverPlayer instanceof GenomeEffectsHolder holder)
			holder.biomorphosis$rebuildEffects();
		GenomeHandler.syncGenomeEffects(serverPlayer, serverPlayer);
		reset(serverPlayer);
	}

	private Vec3 getExitPosition()
	{
		Direction facing = getBlockState().getValue(BlockHelper.BlockProperties.HORIZONTAL_FACING);
		return Vec3.atCenterOf(getBlockPos().relative(facing, 2));
	}

	public static void pauseOnLogout(ServerPlayer player)
	{
		MultiblockChrysalis chrysalis = BlockHelper.castTileEntity(player.serverLevel(), player.blockPosition(), MultiblockChrysalis.class).
				map(MultiblockChrysalis :: getGuiMaster).
				orElse(null);
		if (chrysalis == null || !player.isAlive() || !chrysalis.isMutating(player) ||
				chrysalis.fromGenome == null || chrysalis.toGenome == null)
			return;

		GlobalPos origin = GlobalPos.of(player.level().dimension(), chrysalis.getBlockPos());
		player.setData(Registration.DataAttachmentsReg.PAUSED_MUTATION, Optional.of(new PausedMutation(
				origin, chrysalis.fromGenome, chrysalis.toGenome, chrysalis.timer, chrysalis.mutationTime)));
		chrysalis.reset(player);
		player.setPos(chrysalis.getExitPosition());
	}

	public static void resumeOnLogin(ServerPlayer player)
	{
		player.getExistingData(Registration.DataAttachmentsReg.PAUSED_MUTATION).
				flatMap(saved -> saved).
				filter(saved -> saved.chrysalis().dimension().equals(player.level().dimension()) &&
						player.distanceToSqr(Vec3.atCenterOf(saved.chrysalis().pos())) <= 64).
				flatMap(saved -> BlockHelper.castTileEntity(player.serverLevel(), saved.chrysalis().pos(), MultiblockChrysalis.class)).
				ifPresent(chrysalis -> chrysalis.tryResumeMutation(player));

		if (player.isAlive() && player.serverLevel().getBlockEntity(player.blockPosition()) instanceof MultiblockChrysalis chrysalis &&
				chrysalis.isMaster() && !chrysalis.isMutating(player))
		{
			Vec3 exit = chrysalis.getExitPosition();
			player.teleportTo(exit.x, exit.y, exit.z);
		}
	}

	boolean tryResumeMutation(ServerPlayer player)
	{
		if (!(this.level instanceof ServerLevel serverLevel) || player.level() != serverLevel ||
				!player.isAlive() || this.playerUUID != null || this.timer >= 0 || !isMaster() || this.definition == null ||
				getBlockState().getValue(MultiblockPartBlock.STATE) != MultiblockState.FORMED ||
				ChrysalisOccupant.isLocked(player))
			return false;

		PausedMutation saved = player.getExistingData(Registration.DataAttachmentsReg.PAUSED_MUTATION).
				flatMap(pending -> pending).
				orElse(null);
		if (saved == null || !saved.chrysalis().equals(GlobalPos.of(serverLevel.dimension(), getBlockPos())))
			return false;

		for (BlockPos offset : this.definition.getStructure(serverLevel, getBlockPos()).getParts().keySet())
		{
			BlockPos part = getBlockPos().offset(offset);
			if (!serverLevel.isLoaded(part))
				serverLevel.getChunkAt(part);
		}

		if (!isMultiblockStillValid())
			return false;

		player.closeContainer();
		this.playerUUID = player.getUUID();
		this.fromGenome = saved.fromGenome();
		this.toGenome = saved.toGenome();
		this.timer = saved.remainingTicks();
		this.mutationTime = saved.duration();
		lockPlayer(player);
		updateProgressBar(player);
		setChanged();
		player.removeData(Registration.DataAttachmentsReg.PAUSED_MUTATION);
		return true;
	}

	@Override
	public void onDisassemble()
	{
		if (this.level instanceof ServerLevel serverLevel)
		{
			MultiblockChrysalis master = getGuiMaster();
			if (master != null && master.timer >= 0 && master.playerUUID != null)
			{
				ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(master.playerUUID);
				master.reset(player);
				if (player != null && player.isAlive() && player.level() == serverLevel &&
						player.blockPosition().equals(master.getBlockPos()))
					player.kill();
			}
		}

		super.onDisassemble();
	}

	private void reset(@Nullable ServerPlayer player)
	{
		this.timer = -1;
		this.mutationTime = -1;
		this.toGenome = null;
		this.fromGenome = null;
		this.playerUUID = null;
		this.progressBar.removeAllPlayers();
		if (player != null)
			((ChrysalisOccupant) player).biomorphosis$setInChrysalis(false);
		this.setChanged();
	}
	
	public void tryStartMutation(ServerPlayer player, GenomeInstance toGenome)
	{
		if (this.playerUUID == null || !this.playerUUID.equals(player.getUUID()))
			return;
		
		if (this.timer >= 0 || ChrysalisOccupant.isLocked(player))
			return;
		
		GenomeInstance currentGenome = GenomeHelper.getGenome(player);
		int diff = currentGenome.calculateDiff(toGenome);
		if (diff <= 0)
			return;
		if (!consumeResources(diff))
			return;
		player.removeData(Registration.DataAttachmentsReg.PAUSED_MUTATION);
		player.closeContainer();
		this.playerUUID = player.getUUID();
		this.fromGenome = currentGenome.copy();
		this.toGenome = toGenome;
		this.mutationTime = diff * 10 * 20; // 10 sec 20 ticks
		this.timer = this.mutationTime;
		
		lockPlayer(player);
		
		updateProgressBar(player);
		
		setChanged();
	}
	
	private boolean consumeResources(int diff)
	{
		FluidStack[] toCheckStacks = new FluidStack[]
				{
						new FluidStack(Registration.FluidReg.BIOMASS.still(), diff * 1000),
						new FluidStack(Registration.FluidReg.ACID.still(), diff * 100),
						new FluidStack(Registration.FluidReg.ADRENALINE.still(), diff * 100)
				};
		
		FluidStack biomass = this.fluidHandler.extract(null, toCheckStacks[0], true);
		if (biomass.getAmount() < toCheckStacks[0].getAmount())
			return false;
		FluidStack acid = this.fluidHandler.extract(null, toCheckStacks[1], true);
		if (acid.getAmount() < toCheckStacks[1].getAmount())
			return false;
		FluidStack adrenaline = this.fluidHandler.extract(null, toCheckStacks[2], true);
		if (adrenaline.getAmount() < toCheckStacks[2].getAmount())
			return false;
		
		this.fluidHandler.extract(null, toCheckStacks[0], false);
		this.fluidHandler.extract(null, toCheckStacks[1], false);
		this.fluidHandler.extract(null, toCheckStacks[2], false);
		
		return true;
	}
	
	private void lockPlayer(ServerPlayer player)
	{
		player.stopRiding();
		player.stopUsingItem();
		player.setSprinting(false);
		player.setShiftKeyDown(false);
		player.setJumping(false);
		if (player.isFallFlying())
			player.stopFallFlying();
		WingsEffectType.setFlightInput(player, 0, 0, false, false);
		player.resetFallDistance();
		keepPlayerInside(player);
	}

	private void keepPlayerInside(ServerPlayer player)
	{
		((ChrysalisOccupant) player).biomorphosis$setInChrysalis(true);
		player.setDeltaMovement(Vec3.ZERO);
		Vec3 center = Vec3.atCenterOf(getBlockPos());
		if (!player.position().equals(center))
			player.teleportTo(center.x, center.y, center.z);
	}

	public boolean isMutating(Player player)
	{
		return this.timer >= 0 && player.getUUID().equals(this.playerUUID);
	}

	public void onInteractionStarted(Player player)
	{
		if (this.playerUUID != null || !(this.level instanceof ServerLevel))
			return;
		this.playerUUID = player.getUUID();
		this.setChanged();
	}
	
	public void onInteractionEnd(Player player)
	{
		if (this.timer >= 0 || !player.getUUID().equals(this.playerUUID))
			return;
		this.playerUUID = null;
		this.setChanged();
	}
	
	@Override
	protected void firstTick()
	{
	
	}
	
	@Override
	public void readCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		super.readCustomTag(tag, registries, descrPacket);
		if (!isMaster())
			return;
		this.fluidHandler.deserializeNBT(registries, tag.getCompound(Database.Capabilities.Fluids.HANDLER));
		this.timer = tag.contains("timer") ? tag.getInt("timer") : -1;
		this.mutationTime = tag.getInt("mutation_time");
		this.playerUUID = tag.hasUUID("player_uuid") ? tag.getUUID("player_uuid") : null;
		if (tag.contains("from_genome"))
			this.fromGenome = GenomeInstance.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.getCompound("from_genome")).
					getOrThrow();
		if (tag.contains("to_genome"))
			this.toGenome = GenomeInstance.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.getCompound("to_genome")).
					getOrThrow();
	}
	
	@Override
	public void writeCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		super.writeCustomTag(tag, registries, descrPacket);
		if (!isMaster())
			return;
		tag.put(Database.Capabilities.Fluids.HANDLER, this.fluidHandler.serializeNBT(registries));
		if(this.playerUUID != null)
			tag.putUUID("player_uuid", this.playerUUID);
		tag.putInt("timer", this.timer);
		tag.putInt("mutation_time", this.mutationTime);
		if (this.fromGenome != null)
			GenomeInstance.CODEC.encodeStart(NbtOps.INSTANCE, this.fromGenome).
					map(written -> tag.put("from_genome", written));
		if (this.toGenome != null)
			GenomeInstance.CODEC.encodeStart(NbtOps.INSTANCE, this.toGenome).
					map(written -> tag.put("to_genome", written));
	}
	
	@Override
	public void registerAnimationControllers(PAnimationManager.PAnimationRegistrar<MultiblockChrysalis> registrar)
	{
		registrar.add(() -> state -> ControllerState.STOP);
		//FIXME: add triggering animation
		//triggerableAnim("wave", WAVE_ANIMATION));
	}
	
	@Override
	public @Nullable MultiblockChrysalis getGuiMaster()
	{
		return isMaster() ? this : getMasterPos().flatMap(pos ->
						BlockHelper.castTileEntity(getLevel(), pos, MultiblockChrysalis.class)).
				orElse(null);
	}
	
	@Override
	public Registration.MenuTypeReg.ArgContainer<MultiblockChrysalis, ChrysalisMenu> getContainerType()
	{
		return Registration.MenuTypeReg.CHRYSALIS;
	}
	
	@Override
	public boolean canUseGui(Player player)
	{
		return getMasterPos().map(pos -> (player.
						distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) <= 64) &&
						(this.playerUUID == player.getUUID() || this.playerUUID == null) &&
						this.timer == -1).
				orElse(false);
	}
	
	@Override
	public PAnimationManager<MultiblockChrysalis> getAnimationManager(AnimManagerKey key)
	{
		return this.manager;
	}
	
	public static @Nullable FluidSidedStorage getFluidHandler(MultiblockChrysalis be, Direction ctx)
	{
		return be.isMaster() ? be.fluidHandler : be.getMasterPos().
				flatMap(pos -> BlockHelper.
				castTileEntity(be.getLevel(), pos, MultiblockChrysalis.class).
				map(master -> master.fluidHandler)).
				orElse(null);
	}
	
	private void updateAnimationPeriod(ServerLevel level)
	{
		this.currentAnimationPeriod = level.random.nextIntBetweenInclusive(MIN_ANIM_PERIOD, MAX_ANIM_PERIOD);
		this.animationTimer = this.currentAnimationPeriod;
		//this.triggerAnim("controller", "wave");
	}
}
