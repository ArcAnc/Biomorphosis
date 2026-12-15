/**
 * @author ArcAnc
 * Created at: 10.07.2025
 * Copyright (c) 2025
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.entity.renderer;

import com.arcanc.biomorphosis.content.entity.larva.Larva;
import com.arcanc.biomorphosis.content.gui.framework.component.GuiPulseModel;
import com.arcanc.biomorphosis.util.Database;
import com.arcanc.pulselib.api.registration.PModelRegistrar;
import com.arcanc.pulselib.content.model.baked.PBakedBone;
import com.arcanc.pulselib.content.model.baked.PMeshRenderContext;
import com.arcanc.pulselib.content.model.deformer.*;
import com.arcanc.pulselib.content.renderer.PEntityRenderer;
import com.arcanc.pulselib.content.renderer.modelData.PModelData;
import com.arcanc.pulselib.util.PRenderTypes;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

public class LarvaRenderer extends PEntityRenderer<Larva>
{
	private static final PModelData MODEL_DATA = PModelData.entity(Database.rl("larva"));
	private static final ResourceLocation BODY_TEXTURE = Database.rl("entity/larva/0");
	private static final ResourceLocation COCOON_TEXTURE = Database.rl("entity/larva/1");
	private static final int WAVE_PERIOD_TICKS = 48;
	private static final PChannelReference<Float> WAVE_PHASE = new PChannelReference<>("phase", 0.0f);
	private static final PDeformerStack COCOON_WAVE = PDeformerStack.compile(List.of(
			new PDeformerInstance<>(PWaveDeformer.INSTANCE, new PWaveDefinition(
					new Vector3f(), new Vector3f(0, 1, 0), new Vector3f(1, 0, 0.35f),
					11.0f / 16.0f, 0.0f, 0.85f, PChannelReference.constant(0.032f), WAVE_PHASE))));

	public LarvaRenderer(EntityRendererProvider.Context ctx)
	{
		super(ctx, MODEL_DATA, PRenderTypes.RenderTypeProvider :: trianglesCutout);
	}

	public static GuiPulseModel createPreview()
	{
		return new GuiPulseModel(MODEL_DATA, PRenderTypes.RenderTypeProvider :: trianglesGui, Larva.idleAnimation(),
				new Quaternionf().rotationYXZ(0.95f, -0.48f, -0.1f), 0.5f, 0.55f, 0.94f);
	}

	@Override
	protected PMeshRenderContext resolveBoneRender(Larva larva, PBakedBone bone, PMeshRenderContext inherited, float partialTick)
	{
		if (!bone.name().equals("egg") || !larva.isMorphing())
			return inherited;

		float cycleTick = larva.level().getGameTime() % WAVE_PERIOD_TICKS + partialTick;
		float phase = -Mth.TWO_PI * cycleTick / WAVE_PERIOD_TICKS;
		return inherited.withDeformation(new PMeshDeformation(COCOON_WAVE,
				reference -> reference.equals(WAVE_PHASE) ? phase : reference.defaultValue(), COCOON_WAVE, 1));
	}

	public static void registerTextures(final PModelRegistrar registrar)
	{
		registrar.model(MODEL_DATA).
				texture("0", BODY_TEXTURE).
				texture("1", COCOON_TEXTURE);
	}
}
