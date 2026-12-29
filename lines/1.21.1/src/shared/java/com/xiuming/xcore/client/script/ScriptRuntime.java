package com.xiuming.xcore.client.script;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.xiuming.xcore.client.DemoConfig;
import com.xiuming.xcore.client.Highlights;
import com.xiuming.xcore.client.KeyBinds;
import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.KeybindSettings;
import com.xiuming.xcore.highlight.HighlightSpec;
import com.xiuming.xcore.log.Log;
import com.xiuming.xcore.path.MinecraftPathDriver;
import com.xiuming.xcore.script.ScriptDef;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

public final class ScriptRuntime
{
    public static final String SCOPE = "xcore.script";
    private static final Log LOG = Log.of("xcore");
    private static final Map<String, Boolean> KEY_STATE = new HashMap<String, Boolean>();

    private static ScriptSession session;
    private static MinecraftPathDriver driver;
    private static LocalPlayer driverPlayer;
    private static String sessionDimension = "";
    private static String pauseReason = "";
    private static int statusTicks;

    private ScriptRuntime()
    {
    }

    public static ScriptSession session()
    {
        return session;
    }

    public static boolean running()
    {
        return session != null && !session.finished;
    }

    public static MinecraftPathDriver driver(Minecraft mc)
    {
        if (driver == null || driverPlayer != mc.player)
        {
            if (driver != null)
            {
                driver.detach();
            }

            driver = new MinecraftPathDriver(mc.player);
            driverPlayer = mc.player;
        }

        return driver;
    }

    public static void releaseInput(Minecraft mc)
    {
        if (driver != null)
        {
            driver.detach();
            driver = null;
            driverPlayer = null;
        }
    }

    public static void pauseInput(Minecraft mc)
    {
        if (driver != null && driver.attached())
        {
            driver.release();
        }
    }

    public static void notice(String text)
    {
        final Minecraft mc = Minecraft.getInstance();
        notice(mc, text);
    }

    public static void notice(Minecraft mc, String text)
    {
        if (mc != null && mc.player != null)
        {
            mc.player.displayClientMessage(Component.literal(text == null ? "" : text), true);
        }
    }

    public static void log(String feature, String step, String message)
    {
        LOG.info(feature == null ? "script" : feature, step == null ? "run" : step, "{0}",
                message == null ? "" : message);
    }

    public static void removeHighlights(String tag)
    {
        if (session == null || tag == null)
        {
            return;
        }

        final Iterator<ScriptSession.HighlightMark> it = session.highlights.iterator();

        while (it.hasNext())
        {
            final ScriptSession.HighlightMark mark = it.next();

            if (mark.tag.equals(tag) || mark.tag.startsWith(tag))
            {
                it.remove();
            }
        }
    }

    public static void tick(Minecraft mc)
    {
        if (mc == null)
        {
            return;
        }

        tickSlotOverlayKey(mc);

        if (mc.player == null || mc.level == null)
        {
            if (session != null)
            {
                stopSession(mc, ScriptUi.tr("xcore.script.text.0f09625609"));
            }

            KEY_STATE.clear();
            return;
        }

        final boolean enabled = globallyEnabled();

        if (session != null)
        {
            tickSession(mc, enabled);
            return;
        }

        for (final ScriptDef def : ScriptStore.all())
        {
            if (!def.enabled())
            {
                continue;
            }

            final KeybindSettings settings = KeybindSettings.parse(def.triggerSettings());
            final boolean was = Boolean.TRUE.equals(KEY_STATE.get("trigger:" + def.id()));
            final boolean down = chordDown(mc, def.triggerKey());
            KEY_STATE.put("trigger:" + def.id(), Boolean.valueOf(down));
            final KeybindSettings.ActivateOn activate = settings.activateOn();
            final boolean fire = (activate == KeybindSettings.ActivateOn.RELEASE
                    ? !down && was
                    : (activate == KeybindSettings.ActivateOn.BOTH ? down != was : down && !was));

            if (fire && enabled && mc.screen == null)
            {
                begin(mc, def);
                return;
            }
        }
    }

    public static boolean globallyEnabled()
    {
        try
        {
            final ConfigStore store = DemoConfig.store();
            return store.schema().find("script.enabled") != null && store.get("script.enabled").asBoolean();
        }
        catch (RuntimeException error)
        {
            return false;
        }
    }

    private static void begin(Minecraft mc, ScriptDef def)
    {
        ScriptDef runDef = def;

        if (def.structured())
        {
            def.recompileFlow();
            final List<String> errors = def.validate();

            if (!errors.isEmpty())
            {
                ScriptRuntime.notice(mc, ScriptUi.tr("xcore.script.form.start_blocked") + errors.get(0));
                LOG.warn("script", "start", "flow rejected: {0}", errors.get(0));
                return;
            }

            runDef = ScriptDef.fromMap(def.toMap());
            final List<String> copyErrors = runDef.validate();

            if (!copyErrors.isEmpty())
            {
                ScriptRuntime.notice(mc, ScriptUi.tr("xcore.script.form.start_blocked") + copyErrors.get(0));
                LOG.warn("script", "start", "flow snapshot rejected: {0}", copyErrors.get(0));
                return;
            }
        }

        final ScriptSession s = new ScriptSession(runDef);
        s.start(mc);
        session = s;
        sessionDimension = mc.level.dimension().location().toString();
        pauseReason = "";
        statusTicks = 0;
        log("script", "start", def.id() + " name=" + def.name());

        if (def.showStatus())
        {
            notice(mc, ScriptUi.tr("xcore.script.text.e1493ef559") + def.displayName());
        }

        s.tick(mc);

        if (s.finished)
        {
            finishSession(mc, s.finishReason);
            return;
        }

        submitHighlights(s);
    }

    private static void tickSession(Minecraft mc, boolean enabled)
    {
        final ScriptSession s = session;

        if (!enabled)
        {
            stopSession(mc, ScriptUi.tr("xcore.script.text.9f93dd083e"));
            return;
        }

        if (!s.def.enabled())
        {
            stopSession(mc, ScriptUi.tr("xcore.script.text.64e5a2cfdd"));
            return;
        }

        if (chordPressed(mc, s.def.stopKey(), "stop:" + s.def.id())
                || chordPressed(mc, s.def.triggerKey(), "trigger:" + s.def.id()))
        {
            stopSession(mc, ScriptUi.tr("xcore.script.text.8bca5a2315"));
            return;
        }

        final String pause = pauseReasonFor(mc);

        if (!pause.isEmpty())
        {
            if (!s.paused)
            {
                s.paused = true;
                pauseReason = pause;
                pauseInput(mc);
                statusTicks = 0;
            }

            return;
        }

        if (s.paused)
        {
            s.paused = false;
            pauseReason = "";
            statusTicks = 0;
            notice(mc, ScriptUi.tr("xcore.script.text.89fc808b0d") + s.def.displayName());
        }

        if (s.finished)
        {
            finishSession(mc, s.finishReason);
            return;
        }

        s.tick(mc);

        if (s.finished)
        {
            finishSession(mc, s.finishReason);
            return;
        }

        submitHighlights(s);
        statusTicks++;

        if (s.def.showStatus() && statusTicks % 10 == 0)
        {
            final ScriptDef.Node node = s.currentNode();
            notice(mc, "▶ " + s.def.displayName() + " · " + (node == null ? "-" : ScriptUi.nodeRef(node)));
        }
        else if (!s.def.showStatus() && statusTicks == 1)
        {

            notice(mc, "");
        }
    }

    private static void finishSession(Minecraft mc, String reason)
    {
        final ScriptSession s = session;
        session = null;
        pauseReason = "";
        releaseInput(mc);
        final String text = s.def.displayName() + ScriptUi.tr("xcore.script.text.5f186b066f")
                + (reason == null || reason.isEmpty() || ScriptUi.tr("xcore.script.text.57a7a17755").equals(reason) || ScriptUi.tr("xcore.script.text.27d466cf44").equals(reason)
                        ? ""
                        : ": " + reason);
        notice(mc, text);
        log("script", "stop", s.def.id() + " reason=" + reason);
    }

    private static void stopSession(Minecraft mc, String reason)
    {
        if (session == null)
        {
            return;
        }

        final ScriptSession s = session;

        try
        {
            if (s.op != null)
            {
                s.op.cancel(mc);
            }
        }
        catch (RuntimeException ignored)
        {

        }

        s.op = null;
        s.finished = true;
        session = null;
        pauseReason = "";
        releaseInput(mc);
        notice(mc, s.def.displayName() + ScriptUi.tr("xcore.script.text.dc44fe229e") + reason);
        log("script", "stop", s.def.id() + " stopped=" + reason);
    }

    private static String pauseReasonFor(Minecraft mc)
    {
        if (mc.player == null || mc.level == null)
        {
            return ScriptUi.tr("xcore.script.text.823e2089d6");
        }

        if (mc.screen != null)
        {
            return ScriptUi.tr("xcore.script.text.bb464e77bf");
        }

        if (mc.player.isDeadOrDying() || mc.player.getHealth() <= 0.0F)
        {
            return ScriptUi.tr("xcore.script.text.c887466fc9");
        }

        if (!mc.level.dimension().location().toString().equals(sessionDimension))
        {
            return ScriptUi.tr("xcore.script.text.c060472b1a");
        }

        final long handle = mc.getWindow().getWindow();

        if (InputConstants.isKeyDown(handle, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(handle, GLFW.GLFW_KEY_RIGHT_SHIFT))
        {
            return ScriptUi.tr("xcore.script.text.d1d388b7d9");
        }

        return "";
    }

    private static void submitHighlights(ScriptSession s)
    {
        if (s.highlights.isEmpty())
        {
            return;
        }

        final Iterator<ScriptSession.HighlightMark> it = s.highlights.iterator();

        while (it.hasNext())
        {
            final ScriptSession.HighlightMark mark = it.next();

            if (mark.ticks <= 0)
            {
                it.remove();
                continue;
            }

            final int color = mark.tag.startsWith("stock") ? 0xFF4CFFB0 : 0xFFFFC83C;
            Highlights.INSTANCE.submit(HighlightSpec.box(mark.pos.getX(), mark.pos.getY(), mark.pos.getZ(), 1.0F, 1.0F, 1.0F)
                    .scope(SCOPE).color(color).lineWidth(2.5F).pulse(0.15F).throughWalls(true).build());
            mark.ticks--;
        }
    }

    private static void tickSlotOverlayKey(Minecraft mc)
    {
        if (!(mc.screen instanceof AbstractContainerScreen))
        {
            KEY_STATE.put("slot_overlay", Boolean.FALSE);
            return;
        }

        final long handle = mc.getWindow().getWindow();
        final boolean shift = InputConstants.isKeyDown(handle, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(handle, GLFW.GLFW_KEY_RIGHT_SHIFT);
        final boolean i = InputConstants.isKeyDown(handle, GLFW.GLFW_KEY_I);
        final boolean down = shift && i;
        final boolean was = Boolean.TRUE.equals(KEY_STATE.get("slot_overlay"));
        KEY_STATE.put("slot_overlay", Boolean.valueOf(down));

        if (down && !was)
        {
            final boolean on = SlotNumberOverlay.toggle();
            notice(mc, on ? ScriptUi.tr("xcore.script.text.e5e28a0c13") : ScriptUi.tr("xcore.script.text.844f765eee"));
        }
    }

    private static boolean chordDown(Minecraft mc, String chord)
    {
        if (chord == null || chord.trim().isEmpty())
        {
            return false;
        }

        final int[] keys = KeyBinds.resolveChord(chord);

        if (keys.length == 0)
        {
            return false;
        }

        final long handle = mc.getWindow().getWindow();

        for (final int key : keys)
        {
            if (key <= -100)
            {
                if (GLFW.glfwGetMouseButton(handle, -100 - key) != GLFW.GLFW_PRESS)
                {
                    return false;
                }
            }
            else if (!InputConstants.isKeyDown(handle, key))
            {
                return false;
            }
        }

        return true;
    }

    private static boolean chordPressed(Minecraft mc, String chord, String stateKey)
    {
        final boolean down = chordDown(mc, chord);
        final boolean was = Boolean.TRUE.equals(KEY_STATE.put(stateKey, Boolean.valueOf(down)));
        return down && !was;
    }
}
