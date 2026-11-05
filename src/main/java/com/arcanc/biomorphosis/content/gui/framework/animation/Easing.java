/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.animation;

@FunctionalInterface
public interface Easing
{
	Easing LINEAR = t -> t;
	Easing EASE_IN = t -> t * t;
	Easing EASE_OUT = t -> 1 - (1 - t) * (1 - t);
	Easing EASE_IN_OUT = t -> t < 0.5 ? 2 * t * t : 1 - Math.pow(- 2 * t + 2, 2) / 2;
	Easing IN_CUBIC = t -> t * t * t;
	Easing OUT_CUBIC = t -> 1 - Math.pow(1 - t, 3);
	Easing IN_OUT_CUBIC = t -> t < 0.5 ? 4 * t * t * t : 1 - Math.pow(- 2 * t + 2, 3) / 2;
	Easing BACK = t -> 1 + 2.70158 * Math.pow(t - 1, 3) + 1.70158 * Math.pow(t - 1, 2);
	Easing ELASTIC = t -> t == 0 || t == 1 ? t : Math.pow(2, - 10 * t) * Math.sin((10 * t - 0.75) * (2 * Math.PI / 3)) + 1;

	double apply(double time);
}
