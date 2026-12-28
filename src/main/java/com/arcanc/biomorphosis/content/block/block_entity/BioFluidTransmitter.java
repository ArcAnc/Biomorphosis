/**
 * @author ArcAnc
 * Created at: 04.03.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.block.block_entity;

import com.arcanc.biomorphosis.content.block.BioFluidTransmitterBlock;
import com.arcanc.biomorphosis.content.block.BlockInterfaces;
import com.arcanc.biomorphosis.content.registration.Registration;
import com.arcanc.biomorphosis.content.transport.peristalsis.PeristalticNetwork;
import com.arcanc.biomorphosis.data.tags.base.BioBlockTags;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.pulselib.content.animatable.AnimManagerKey;
import com.arcanc.pulselib.content.animatable.PAnimatable;
import com.arcanc.pulselib.content.animatable.PAnimationManager;
import com.arcanc.pulselib.content.model.animation.PRawAnimation;
import com.arcanc.pulselib.util.helpers.PLibHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

public class BioFluidTransmitter extends BioBaseBlockEntity implements BlockInterfaces.IWrencheable, PAnimatable<BioFluidTransmitter>
{
	public static final PRawAnimation IDLE = PRawAnimation.begin().thenLoop("idle").build();
	private static final PRawAnimation PUMP = PRawAnimation.begin().thenLoop("pump").build();

	private final PAnimationManager<BioFluidTransmitter> manager = PLibHelper.createManager(this);
	private boolean enabled = true;

	public BioFluidTransmitter(BlockPos pos, BlockState state)
	{
		super(Registration.BETypeReg.BE_FLUID_TRANSMITTER.get(), pos, state);
	}

	@Override
	public void registerAnimationControllers(PAnimationManager.PAnimationRegistrar<BioFluidTransmitter> registrar)
	{
		registrar.add(() -> state ->
		{
			state.controller().play(this.enabled ? PUMP : IDLE);
			return state.controller().getState();
		});
	}

	@Override
	public PAnimationManager<BioFluidTransmitter> getAnimationManager(AnimManagerKey key)
	{
		return this.manager;
	}

	@Override
	protected void firstTick()
	{
		notifyNetwork();
	}

	@Override
	public void setRemoved()
	{
		super.setRemoved();
		notifyNetwork();
	}

	@Override
	public void setBlockState(BlockState state)
	{
		super.setBlockState(state);
		notifyNetwork();
	}

	private void notifyNetwork()
	{
		if (this.level instanceof ServerLevel server)
			PeristalticNetwork.organChanged(server, getBlockPos());
	}

	public boolean suppliesPower(ServerLevel level)
	{
		if (!this.enabled || isRemoved() || this.level != level || !getBlockState().hasProperty(BioFluidTransmitterBlock.FACING))
			return false;
		for (Direction direction : Direction.values())
		{
			BlockPos neighbor = getBlockPos().relative(direction);
			LevelChunk chunk = level.getChunkSource().getChunkNow(neighbor.getX() >> 4, neighbor.getZ() >> 4);
			if (chunk != null && chunk.getBlockState(neighbor).is(BioBlockTags.NORPH))
				return true;
		}
		return false;
	}

	public void setEnabled(boolean enabled)
	{
		if (this.level instanceof ServerLevel && this.enabled != enabled)
		{
			this.enabled = enabled;
			setChanged();
		}
	}

	@Override
	public InteractionResult onUsed(ItemStack stack, UseOnContext context)
	{
		Player player = context.getPlayer();
		if (player == null || !player.mayBuild() || !context.getLevel().mayInteract(player, getBlockPos()))
			return InteractionResult.PASS;
		if (!context.getLevel().isClientSide())
		{
			setEnabled(!this.enabled);
			player.displayClientMessage(Component.translatable(this.enabled ? Database.GUI.Peristalsis.ORGAN_ENABLED :
					Database.GUI.Peristalsis.ORGAN_DISABLED), true);
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
	}

	@Override
	public void readCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		this.enabled = !tag.contains(Database.Transport.TRANSMITTER_ENABLED) || tag.getBoolean(Database.Transport.TRANSMITTER_ENABLED);
	}

	@Override
	public void writeCustomTag(CompoundTag tag, HolderLookup.Provider registries, boolean descrPacket)
	{
		tag.putBoolean(Database.Transport.TRANSMITTER_ENABLED, this.enabled);
	}
}
