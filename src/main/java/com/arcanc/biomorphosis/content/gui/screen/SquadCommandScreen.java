/**
 * @author ArcAnc
 * Created at: 29.11.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.screen;

import com.arcanc.biomorphosis.content.entity.squad.SquadFormation;
import com.arcanc.biomorphosis.content.entity.squad.SquadOrders;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SSquadControl;
import com.arcanc.biomorphosis.content.network.packets.C2SSquadAbility;
import com.arcanc.biomorphosis.content.network.packets.S2CSquadControl;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Optional;

public final class SquadCommandScreen extends Screen
{
	private static final int WIDTH = 238;
	private static final int HEIGHT = 165;
	private S2CSquadControl view;

	private SquadCommandScreen(S2CSquadControl view)
	{
		super(Component.translatable(Database.SquadControl.TITLE));
		this.view = view;
	}

	public static void receive(S2CSquadControl packet)
	{
		Minecraft client = RenderHelper.mc();
		if (client.player == null)
			return;
		if (client.screen instanceof SquadCommandScreen menu)
		{
			menu.view = packet;
			menu.rebuildWidgets();
		}
		else if (packet.open() && client.screen == null)
			client.setScreen(new SquadCommandScreen(packet));
	}

	@Override
	protected void init()
	{
		int left = (this.width - WIDTH) / 2;
		int top = (this.height - HEIGHT) / 2;
		for (int index = 0; index < this.view.slots().size(); index++)
		{
			int slot = index + 1;
			Button button = addRenderableWidget(Button.builder(Component.literal(Integer.toString(slot)),
					ignored -> NetworkEngine.sendToServer(new C2SSquadControl(slot, Optional.empty(), Optional.empty()))).
					bounds(left + 10 + index * 36, top + 28, 32, 20).build());
			button.active = slot != this.view.selected();
		}
		int selected = this.view.selected();
		boolean canOrder = selected > 0 && selected <= this.view.slots().size() && this.view.slots().get(selected - 1).count() > 0;
		SquadOrders.Kind[] kinds = SquadOrders.Kind.values();
		int orderWidth = (WIDTH - 18) / kinds.length;
		for (int index = 0; index < kinds.length; index++)
		{
			SquadOrders.Kind kind = kinds[index];
			Button button = addRenderableWidget(Button.builder(kind.label(), ignored ->
			{
				NetworkEngine.sendToServer(new C2SSquadControl(selected, Optional.of(kind), Optional.empty()));
				onClose();
			}).bounds(left + 9 + index * orderWidth, top + 80, orderWidth - 3, 20).build());
			if (kind == SquadOrders.Kind.ATTACK)
				button.setTooltip(Tooltip.create(Component.translatable(Database.SquadControl.ATTACK_HINT)));
			button.active = canOrder;
		}

		SquadFormation[] formations = SquadFormation.values();
		for (int index = 0; index < formations.length; index++)
		{
			SquadFormation formation = formations[index];
			Button button = addRenderableWidget(Button.builder(formation.label(),
					ignored -> NetworkEngine.sendToServer(new C2SSquadControl(selected, Optional.empty(), Optional.of(formation)))).
					bounds(left + 9 + index * 74, top + 106, 70, 20).build());
			button.active = selected > 0 && selected <= this.view.slots().size() &&
					this.view.slots().get(selected - 1).formation() != formation;
		}
		Button abilities = addRenderableWidget(Button.builder(Component.translatable(Database.SquadControl.ABILITIES), ignored ->
		{
			NetworkEngine.sendToServer(new C2SSquadAbility(selected));
			onClose();
		}).bounds(left + 9, top + 132, 218, 20).build());
		abilities.active = canOrder;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		int left = (this.width - WIDTH) / 2;
		int top = (this.height - HEIGHT) / 2;
		graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xed282026);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, top + 11, 0xffffff);
		int selected = this.view.selected();
		Component status = Component.translatable(Database.SquadControl.NO_SQUAD);
		if (selected > 0 && selected <= this.view.slots().size())
		{
			S2CSquadControl.Slot slot = this.view.slots().get(selected - 1);
			status = Component.translatable(Database.SquadControl.STATUS, selected, slot.count(), slot.order().label());
		}
		graphics.drawCenteredString(this.font, status, this.width / 2, top + 59, 0xf2c7d8);
		super.render(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
	}

	@Override
	public boolean isPauseScreen()
	{
		return false;
	}
}
