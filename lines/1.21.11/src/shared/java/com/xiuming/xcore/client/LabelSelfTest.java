package com.xiuming.xcore.client;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.highlight.HighlightLabelSpec;

import org.joml.Matrix4f;

import net.minecraft.client.Minecraft;

public final class LabelSelfTest
{
    private static boolean ran;
    private static int ticks;
    private static int ok;
    private static int fail;

    private LabelSelfTest()
    {
    }

    public static void tick(Minecraft minecraft)
    {
        if (ran || !Boolean.getBoolean("xcore.selftest.label") || minecraft == null)
        {
            return;
        }

        ticks++;

        if (ticks < 20)
        {
            return;
        }

        ran = true;
        run();
    }

    private static void run()
    {
        final ConfigStore store = DemoConfig.store();

        if (store == null)
        {
            System.out.println("[XCORE-LABEL] SELFTEST skipped: no config store");
            return;
        }

        final boolean oldEnabled = store.get("highlight.label.enabled").asBoolean();

        try
        {
            store.set("highlight.label.enabled", OptionValue.ofBoolean(true));
            final HighlightLabels labels = HighlightLabels.INSTANCE;
            labels.clear();
            final HighlightLabelSpec a = HighlightLabelSpec.label(0, 0, 0).icon("minecraft:stone").line("A")
                    .count(3L).durationMs(1000L).build();
            final HighlightLabelSpec b = HighlightLabelSpec.label(1, 0, 0).icon("minecraft:dirt").line("B")
                    .count(5L).durationMs(1000L).build();
            labels.submit(a);
            verify("submit enters queue", labels.size() == 1);
            labels.submit(a);
            verify("same anchor refreshes instead of duplicating", labels.size() == 1);
            labels.submit(b);
            verify("second anchor enters queue", labels.size() == 2);
            labels.clearScope("xcore");
            verify("clearScope removes default scope", labels.size() == 0);
            labels.submit(HighlightLabelSpec.label(2, 0, 0).scope("other").line("C").build());
            labels.clearScope("xcore");
            verify("clearScope keeps other scope", labels.size() == 1);
            labels.clear();
            verify("clear empties queue", labels.size() == 0);
            labels.submit(HighlightLabelSpec.label(3, 0, 0).line("T").durationMs(100L).build());
            verify("short label queued", labels.size() == 1);
            final Minecraft minecraft = Minecraft.getInstance();
            labels.tick(minecraft);
            labels.tick(minecraft);
            labels.tick(minecraft);
            verify("label expires after duration", labels.size() == 0);
            store.set("highlight.label.enabled", OptionValue.ofBoolean(false));
            labels.submit(a);
            verify("disabled gate rejects submit", labels.size() == 0);
            labels.tick(minecraft);
            labels.clear();

            final Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(70.0D), 16.0F / 9.0F, 0.05F,
                    256.0F);
            final Matrix4f view = new Matrix4f().translate(0.0F, 0.0F, -6.0F);
            final double[] p0 = new double[2];
            final double[] p1 = new double[2];
            final boolean ok0 = HighlightLabelOverlay.projectForTest(view, proj, 0.5D, 1.0D, 0.5D, 1920, 1080, p0);
            final boolean ok1 = HighlightLabelOverlay.projectForTest(view, proj, 1.5D, 1.0D, 0.5D, 1920, 1080, p1);
            verify("adjacent anchors both project", ok0 && ok1);
            verify("adjacent anchors project to distinct x", ok0 && ok1
                    && Math.abs(p1[0] - p0[0]) > 1.0D);
            verify("+x anchor is right of origin anchor", ok0 && ok1 && p1[0] > p0[0]);
            final double[] behind = new double[2];
            verify("behind-camera anchor rejected",
                    !HighlightLabelOverlay.projectForTest(view, proj, 0.5D, 1.0D, 20.5D, 1920, 1080, behind));
        }
        catch (Throwable t)
        {
            fail++;
            System.out.println("[XCORE-LABEL] FAIL exception " + t);
        }
        finally
        {
            try
            {
                store.set("highlight.label.enabled", OptionValue.ofBoolean(oldEnabled));
            }
            catch (Throwable ignored)
            {
            }

            HighlightLabels.INSTANCE.clear();
        }

        System.out.println("[XCORE-LABEL] SELFTEST DONE ok=" + ok + " fail=" + fail);
    }

    private static void verify(String name, boolean condition)
    {
        if (condition)
        {
            ok++;
            System.out.println("[XCORE-LABEL] PASS " + name);
        }
        else
        {
            fail++;
            System.out.println("[XCORE-LABEL] FAIL " + name);
        }
    }
}
