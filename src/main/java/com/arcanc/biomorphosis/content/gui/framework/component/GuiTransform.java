/**
 * @author ArcAnc
 * Created at: 25.10.2026
 * Copyright (c) 2026
 * <p>
 * This code is licensed under "Arc's License of Common Sense"
 * Details can be found in the license file in the root folder of this project
 */

package com.arcanc.biomorphosis.content.gui.framework.component;

public final class GuiTransform
{
	private double a = 1, b, c, d = 1, tx, ty;

	public void set(double a, double b, double c, double d, double tx, double ty)
	{
		this.a = a;
		this.b = b;
		this.c = c;
		this.d = d;
		this.tx = tx;
		this.ty = ty;
	}

	public void compose(GuiTransform parent, double x, double y, double sx, double sy, double rotation, double pivotX, double pivotY)
	{
		double cos = Math.cos(rotation), sin = Math.sin(rotation);
		double la = cos * sx, lb = sin * sx, lc = - sin * sy, ld = cos * sy;
		double lx = x + pivotX - la * pivotX - lc * pivotY;
		double ly = y + pivotY - lb * pivotX - ld * pivotY;
		set(parent.a * la + parent.c * lb, parent.b * la + parent.d * lb, parent.a * lc + parent.c * ld, parent.b * lc + parent.d * ld, parent.globalX(lx, ly), parent.globalY(lx, ly));
	}

	public double globalX(double x, double y)
	{
		return this.a * x + this.c * y + this.tx;
	}

	public double globalY(double x, double y)
	{
		return this.b * x + this.d * y + this.ty;
	}

	public boolean invertible()
	{
		return Math.abs(this.a * this.d - this.b * this.c) > 1.0e-10;
	}

	public double localX(double x, double y)
	{
		return (this.d * (x - this.tx) - this.c * (y - this.ty)) / (this.a * this.d - this.b * this.c);
	}

	public double localY(double x, double y)
	{
		return (- this.b * (x - this.tx) + this.a * (y - this.ty)) / (this.a * this.d - this.b * this.c);
	}
}
