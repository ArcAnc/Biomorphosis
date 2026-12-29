/**
 * @author ArcAnc
 * Created at: 16.12.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.transport.receptor;

import com.arcanc.biomorphosis.content.worldobject.WorldObjectType;
import com.arcanc.biomorphosis.content.worldobject.WorldObjectTypes;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.biomorphosis.util.helper.MathHelper;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.BiConsumer;

import static com.arcanc.biomorphosis.content.transport.receptor.ReceptorMode.Field.*;

public final class ReceptorTypes
{
	public static final ResourceKey<Registry<ReceptorMode>> MODE_KEY = ResourceKey.createRegistryKey(Database.Receptors.MODE_REGISTRY);
	private static final DeferredRegister<ReceptorMode> TYPES = DeferredRegister.create(MODE_KEY, Database.MOD_ID);
	private static final DeferredRegister<WorldObjectType<?>> OBJECT_TYPES = DeferredRegister.create(WorldObjectTypes.KEY, Database.MOD_ID);
	public static final Registry<ReceptorMode> MODES = TYPES.makeRegistry(builder -> builder.sync(true));

	public static final DeferredHolder<ReceptorMode, ReceptorMode> SERVO = TYPES.register(Database.Receptors.SERVO.getPath(), () ->
			new Mode(Database.GUI.Receptors.SERVO, MathHelper.ColorHelper.color(255, 161, 77), 1.35, 4, List.of(SOURCE, RECIPIENT, SAMPLE, AMOUNT,
					INTERVAL, PRIORITY, RESERVE, EXTRACTION), (object, planner) -> planner.offer(object)));
	public static final DeferredHolder<ReceptorMode, ReceptorMode> FILTER = TYPES.register(Database.Receptors.FILTER.getPath(), () ->
			new Mode(Database.GUI.Receptors.FILTER, MathHelper.ColorHelper.color(196, 119, 221), 0.72, 64000, List.of(SAMPLE, AMOUNT, DIRECTION, DENY),
					(object, planner) -> planner.restrict(object, (level, resource, forward) ->
					{
						ReceptorSettings settings = object.configuration().settings();
						return settings.defined(level) && settings.direction().allows(forward) &&
								resource.amount() <= settings.amount() && settings.matches(level, resource) != settings.deny();
					})));
	public static final DeferredHolder<ReceptorMode, ReceptorMode> RETRIEVER = TYPES.register(Database.Receptors.RETRIEVER.getPath(), () ->
			new Mode(Database.GUI.Receptors.RETRIEVER, MathHelper.ColorHelper.color(91, 201, 295), 1.7, 4, List.of(RECIPIENT, SAMPLE, AMOUNT, PRIORITY,
					TARGET_STOCK, SOURCES), (object, planner) -> planner.request(object)));
	public static final DeferredHolder<WorldObjectType<?>, WorldObjectType<ReceptorObject>> RECEPTOR =
			OBJECT_TYPES.register(Database.Receptors.OBJECT.getPath(), () -> new WorldObjectType<>(ReceptorObject.CODEC, ReceptorObject.VIEW_CODEC));

	private ReceptorTypes()
	{
	}

	public static void register(IEventBus bus)
	{
		TYPES.register(bus);
		OBJECT_TYPES.register(bus);
	}

	private record Mode(String translationKey, int color, double shape, int defaultAmount, List<ReceptorMode.Field> fields,
						BiConsumer<ReceptorObject, Planner> behavior) implements ReceptorMode
	{
		@Override
		public void contribute(ReceptorObject object, Planner planner)
		{
			this.behavior.accept(object, planner);
		}
	}
}
