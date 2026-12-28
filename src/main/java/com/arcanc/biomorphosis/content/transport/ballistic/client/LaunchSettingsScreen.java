/**
 * @author ArcAnc
 * Created at: 28.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.ballistic.client;

import com.arcanc.biomorphosis.content.block.BioBallisticLauncherBlock;
import com.arcanc.biomorphosis.content.network.NetworkEngine;
import com.arcanc.biomorphosis.content.network.packets.C2SLaunchPreview;
import com.arcanc.biomorphosis.content.network.packets.C2SLaunchSettings;
import com.arcanc.biomorphosis.content.network.packets.S2CBallisticAim;
import com.arcanc.biomorphosis.content.transport.ballistic.BallisticNetwork;
import com.arcanc.biomorphosis.content.transport.ballistic.LaunchSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Locale;

import static com.arcanc.biomorphosis.content.block.BioBallisticOrganBlock.message;

public final class LaunchSettingsScreen extends Screen
{
	private static final int MINT = 0xff94e3cf;
	private static final int AMBER = 0xffffc888;
	private static final int TEXT = 0xfff7eaf0;
	private S2CBallisticAim view;
	private final EditBox[] fields = new EditBox[3];
	private int left;
	private int top;
	private Button apply;

	private LaunchSettingsScreen(S2CBallisticAim view)
	{
		super(message("limits_title"));
		this.view = view;
	}

	public static void open(S2CBallisticAim view)
	{
		Minecraft game = Minecraft.getInstance();
		if (game.screen == null && game.level != null && game.level.dimension().location().equals(view.dimension()))
			game.setScreen(new LaunchSettingsScreen(view));
	}

	public static void refresh(S2CBallisticAim update)
	{
		Screen current = Minecraft.getInstance().screen;
		if (current instanceof LaunchSettingsScreen screen && matches(screen.view, update))
			screen.view = update;
		else if (current instanceof BallisticAimScreen aim)
			aim.refresh(update);
	}

	static boolean matches(S2CBallisticAim current, S2CBallisticAim update)
	{
		return current.dimension().equals(update.dimension()) && current.launcher().equals(update.launcher());
	}

	static void request(S2CBallisticAim view)
	{
		NetworkEngine.sendToServer(new C2SLaunchPreview(view.dimension(), view.launcher()));
	}

	@Override
	public void tick()
	{
		Minecraft game = Minecraft.getInstance();
		if (game.player == null || game.level == null || !game.player.isAlive() ||
				!game.level.dimension().location().equals(this.view.dimension()) ||
				!game.player.canInteractWithBlock(this.view.launcher(), 0) ||
				!(game.level.getBlockState(this.view.launcher()).getBlock() instanceof BioBallisticLauncherBlock))
			onClose();
		else if (game.player.tickCount % 20 == 0)
			request(this.view);
	}

	@Override
	protected void init()
	{
		this.left = (this.width - 288) / 2;
		this.top = (this.height - 222) / 2;
		LaunchSettings limits = this.view.snapshot().settings();
		field(0, "limits_items", limits.items(), BallisticNetwork.ITEM_LIMIT, 1);
		field(1, "limits_fluid", limits.fluid(), BallisticNetwork.FLUID_LIMIT, 50);
		field(2, "limits_mass", limits.mass(), LaunchSettings.MAX_MASS, 0.05);
		addRenderableWidget(Button.builder(message("limits_reset"), button ->
		{
			for (EditBox field : this.fields)
				field.setValue("0");
		}).bounds(this.left + 14, this.top + 192, 106, 20).build());
		this.apply = addRenderableWidget(Button.builder(message("limits_apply"), button ->
		{
			LaunchSettings settings = read();
			if (settings == null)
				return;
			NetworkEngine.sendToServer(new C2SLaunchSettings(this.view.dimension(), this.view.launcher(),
					settings.items(), settings.fluid(), settings.mass()));
			onClose();
		}).bounds(this.left + 126, this.top + 192, 148, 20).build());
	}

	private void field(int index, String key, double initial, double maximum, double step)
	{
		int y = this.top + 68 + index * 23;
		EditBox input = new EditBox(this.font, this.left + 168, y, 84, 18, message(key));
		input.setMaxLength(16);
		input.setFilter(value -> value.matches(index == 2 ? "[0-9]{0,7}([.,][0-9]{0,8})?" : "[0-9]{0,4}"));
		input.setValue(this.fields[index] == null ? decimal(initial) : this.fields[index].getValue());
		this.fields[index] = addRenderableWidget(input);
		for (int sign : new int[]{-1, 1})
			addRenderableWidget(Button.builder(Component.literal(sign < 0 ? "−" : "+"), button ->
			{
				double value = number(input);
				double delta = sign * step * (hasShiftDown() ? 10 : 1);
				input.setValue(decimal(Math.clamp((Double.isFinite(value) ? value : 0) + delta, 0, maximum)));
			}).bounds(this.left + (sign < 0 ? 146 : 256), y, 18, 18).build());
	}

	private static String decimal(double value)
	{
		return BigDecimal.valueOf(value).setScale(8, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
	}

	private static double number(EditBox input)
	{
		try
		{
			return Double.parseDouble(input.getValue().replace(',', '.'));
		}
		catch (NumberFormatException ignored)
		{
			return Double.NaN;
		}
	}

	private @Nullable LaunchSettings read()
	{
		double items = number(this.fields[0]);
		double fluid = number(this.fields[1]);
		double mass = number(this.fields[2]);
		if (!Double.isFinite(items) || !Double.isFinite(fluid) || !LaunchSettings.valid((int)items, (int)fluid, mass))
			return null;
		return new LaunchSettings((int)items, (int)fluid, mass);
	}

	private void reservoir(GuiGraphics graphics, LaunchSettings.Buffer buffer, boolean liquid)
	{
		int x = this.left + (liquid ? 150 : 14);
		int y = this.top + 26;
		int color = liquid ? MINT : AMBER;
		int limit = liquid ? BallisticNetwork.FLUID_LIMIT : BallisticNetwork.ITEM_LIMIT;
		Component name = buffer.stored() == 0 ? message(liquid ? "limits_no_fluid" : "limits_no_items") : buffer.name();
		graphics.drawString(this.font, this.font.plainSubstrByWidth(name.getString(), 123), x, y, color);
		graphics.fill(x, y + 12, x + 124, y + 17, 0xff553747);
		if (buffer.stored() > 0)
			graphics.fill(x, y + 12, x + Math.max(1, 124 * buffer.stored() / limit), y + 17, color);
		graphics.drawString(this.font, buffer.stored() + " / " + limit + (liquid ? " mB" : ""), x, y + 21, TEXT);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		super.renderBackground(graphics, mouseX, mouseY, partialTick);
		int x = this.left;
		int y = this.top;
		graphics.fill(x + 5, y, x + 283, y + 222, 0xff91526b);
		graphics.fill(x, y + 5, x + 288, y + 217, 0xff91526b);
		graphics.fillGradient(x + 2, y + 2, x + 286, y + 220, 0xff392333, 0xff1f1423);
		graphics.drawCenteredString(this.font, this.title, x + 144, y + 9, TEXT);
		LaunchSettings.Snapshot snapshot = this.view.snapshot();
		reservoir(graphics, snapshot.items(), false);
		reservoir(graphics, snapshot.fluid(), true);
		graphics.fill(x + 14, y + 61, x + 274, y + 62, 0xff91526b);
		for (int i = 0; i < this.fields.length; i++)
			graphics.drawString(this.font, this.fields[i].getMessage(), x + 14, y + 73 + i * 23, TEXT);
		graphics.drawCenteredString(this.font, message("limits_hint"), x + 144, y + 138, 0xffdbb5c5);
		LaunchSettings limits = read();
		this.apply.active = limits != null;
		if (limits == null)
			graphics.drawCenteredString(this.font, message("limits_invalid"), x + 144, y + 163, AMBER);
		else
		{
			LaunchSettings.Buffer next = snapshot.next(limits);
			boolean liquid = next == snapshot.fluid();
			boolean ready = limits.accepts(liquid, next.amount(), next.mass());
			boolean fits = limits.accepts(liquid, next.capacity(), next.masses().total(next.capacity()));
			String status = snapshot.speed() == 0 ? "limits_aim" : ready ? "limits_ready" :
					next.stored() > 0 && !fits ? "limits_capacity" : "limits_wait";
			String quantity = (ready ? next.amount() : next.capacity()) + (liquid ? " mB" : "");
			graphics.drawCenteredString(this.font, message(status, quantity), x + 144, y + 153,
					ready && snapshot.speed() > 0 ? MINT : AMBER);
			graphics.drawCenteredString(this.font, message("limits_stats", format(next.mass()), format(snapshot.speed()),
					format(next.energy(snapshot.speed()))), x + 144, y + 169, TEXT);
		}
	}

	static String format(double value)
	{
		return String.format(Locale.ROOT, "%.3f", value);
	}

	@Override
	public boolean isPauseScreen()
	{
		return false;
	}
}
