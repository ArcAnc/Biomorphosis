/**
 * @author ArcAnc
 * Created at: 22.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.vessel.client;

import com.arcanc.biomorphosis.content.gui.framework.component.GuiButton;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiPanel;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiText;
import com.arcanc.biomorphosis.content.gui.framework.render.GuiScene;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SVesselWall;
import com.arcanc.biomorphosis.content.network.packets.S2CVesselWall;
import com.arcanc.biomorphosis.content.transport.vessel.VesselWall;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class VesselWallScreen extends Screen
{
	private static final int WIDTH = 336;
	private static final int PAGE = 14;
	private static final int TEXT = 0xfff7eaf0;
	private final S2CVesselWall view;
	private final Set<ResourceLocation> selected;
	private VesselWall.Mode mode;
	private int page;
	private int panelHeight;
	private GuiScene scene = new GuiScene(WIDTH, 0);

	private VesselWallScreen(S2CVesselWall view)
	{
		super(Component.translatable(Database.GUI.WorldObjects.WALL));
		this.view = view;
		this.mode = view.wall().mode();
		this.selected = new HashSet<>(view.wall().groups());
		this.selected.retainAll(view.groups());
	}

	public static void open(S2CVesselWall view)
	{
		Minecraft game = RenderHelper.mc();
		if (game.level != null && game.level.dimension().location().equals(view.dimension()))
			game.setScreen(new VesselWallScreen(view));
	}

	@Override
	protected void init()
	{
		this.scene.close();
		boolean selective = this.mode == VesselWall.Mode.SELECTIVE;
		int rows = selective ? (Math.min(PAGE, this.view.groups().size()) + 1) / 2 : 0;
		this.panelHeight = 100 + rows * 20;
		this.scene = new GuiScene(WIDTH, this.panelHeight);
		this.scene.add(new GuiPanel(WIDTH, this.panelHeight, 0xff81576e));
		this.scene.add(new GuiPanel(WIDTH - 2, this.panelHeight - 2, 0xff261b24)).position(1, 1);
		this.scene.add(new GuiText(this.title.getString(), TEXT)).position(10, 10);
		for (VesselWall.Mode option : VesselWall.Mode.values())
			button(Component.translatable(option.translationKey()), 10 + 106 * option.ordinal(), 26, 104, this.mode == option, () ->
			{
				this.mode = option;
				init();
			});
		String help = selective && this.selected.isEmpty() ? Database.GUI.WorldObjects.WALL + ".empty" : this.mode.translationKey() + ".help";
		this.scene.add(new GuiText(Component.translatable(help).getString(), 0xffcdb6c4)).position(10, 51);
		if (selective)
			groups();
		button(CommonComponents.GUI_CANCEL, WIDTH - 154, this.panelHeight - 28, 70, false, this :: onClose);
		button(Component.translatable(Database.GUI.Receptors.APPLY), WIDTH - 80, this.panelHeight - 28, 70, true, this :: apply);
	}

	private void groups()
	{
		List<ResourceLocation> groups = this.view.groups();
		for (int slot = 0; slot < PAGE && this.page * PAGE + slot < groups.size(); slot++)
		{
			ResourceLocation id = groups.get(this.page * PAGE + slot);
			boolean enabled = this.selected.contains(id);
			MutableComponent label = Component.literal(enabled ? "[+] " : "[ ] ").append(groupName(id));
			button(label, 10 + 159 * (slot % 2), 66 + 20 * (slot / 2), 157, enabled, () ->
			{
				if (!this.selected.remove(id))
					this.selected.add(id);
				init();
			});
		}
		int pages = (groups.size() + PAGE - 1) / PAGE;
		if (pages > 1)
		{
			int y = this.panelHeight - 28;
			button(Component.literal("<"), 10, y, 20, false, () -> turn(-1, pages));
			this.scene.add(new GuiText((this.page + 1) + " / " + pages, TEXT)).position(39, y + 5);
			button(Component.literal(">"), 84, y, 20, false, () -> turn(1, pages));
		}
	}

	public static Component groupName(ResourceLocation id)
	{
		return Component.translatableWithFallback(id.toLanguageKey(Database.GUI.WorldObjects.WALL + ".group"), id.toString());
	}

	private void turn(int step, int pages)
	{
		this.page = Math.floorMod(this.page + step, pages);
		init();
	}

	private void button(Component label, int x, int y, int width, boolean active, Runnable action)
	{
		this.scene.add(new GuiButton(this.font, label, width, 18, active ? 0xff376353 : 0xff53384a,
				active ? 0xff47876e : 0xff80556d, TEXT, action)).position(x, y);
	}

	private void apply()
	{
		VesselWall wall = new VesselWall(this.mode, this.selected);
		NetworkEngine.sendToServer(new C2SVesselWall(this.view.dimension(), this.view.id(), this.view.revision(), this.view.distance(), wall));
		onClose();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		graphics.fill(0, 0, this.width, this.height, 0x77000000);
		float scale = Math.min(1, Math.min((this.width - 12f) / WIDTH, (this.height - 12f) / this.panelHeight));
		graphics.pose().pushPose();
		graphics.pose().translate((this.width - WIDTH * scale) / 2, (this.height - this.panelHeight * scale) / 2, 0);
		graphics.pose().scale(scale, scale, 1);
		this.scene.render(graphics, mouseX, mouseY, partialTick);
		graphics.pose().popPose();
	}

	@Override
	public boolean mouseClicked(double x, double y, int button)
	{
		return this.scene.mouseClicked(x, y, button) || super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseReleased(double x, double y, int button)
	{
		return this.scene.mouseReleased(x, y, button) || super.mouseReleased(x, y, button);
	}

	@Override
	public boolean isPauseScreen()
	{
		return false;
	}

	@Override
	public void removed()
	{
		this.scene.close();
		super.removed();
	}
}
