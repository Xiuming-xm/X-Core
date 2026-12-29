package com.xiuming.xcore.text;

public final class RainbowText
{

    public static final long CYCLE_MS = 4000L;

    public static final float STEP = 0.035F;

    private RainbowText()
    {
    }

    public static float baseHue(long timeMs)
    {
        long mod = timeMs % CYCLE_MS;
        if (mod < 0L)
        {
            mod += CYCLE_MS;
        }
        return (float) ((double) mod / (double) CYCLE_MS);
    }

    public static int colorAt(float baseHue, int index)
    {
        float hue = baseHue + index * STEP;
        hue -= (float) Math.floor(hue);
        return 0xFF000000 | hsvToRgb(hue, 0.85F, 1.0F);
    }

    public static int hsvToRgb(float hue, float saturation, float value)
    {
        float h = (hue - (float) Math.floor(hue)) * 6.0F;
        int i = (int) h;
        float f = h - i;
        float p = value * (1.0F - saturation);
        float q = value * (1.0F - saturation * f);
        float t = value * (1.0F - saturation * (1.0F - f));

        float r;
        float g;
        float b;

        switch (i)
        {
            case 0: r = value; g = t; b = p; break;
            case 1: r = q; g = value; b = p; break;
            case 2: r = p; g = value; b = t; break;
            case 3: r = p; g = q; b = value; break;
            case 4: r = t; g = p; b = value; break;
            default: r = value; g = p; b = q; break;
        }

        int ri = (int) (r * 255.0F + 0.5F);
        int gi = (int) (g * 255.0F + 0.5F);
        int bi = (int) (b * 255.0F + 0.5F);
        return (ri << 16) | (gi << 8) | bi;
    }
}
