package com.xiuming.xcore.client.script;

import java.util.Locale;

import com.xiuming.xcore.script.ScriptDef;
import com.xiuming.xcore.script.ScriptRot;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.lwjgl.glfw.GLFW;

public final class ScriptClickRecorder
{
    private static Screen parent;
    private static ScriptDef def;
    private static String nodeId;
    private static boolean recording;
    private static boolean wasDown;

    private ScriptClickRecorder()
    {
    }

    public static void begin(Screen parent, ScriptDef def, String nodeId)
    {
        ScriptClickRecorder.parent = parent;
        ScriptClickRecorder.def = def;
        ScriptClickRecorder.nodeId = nodeId;
        ScriptClickRecorder.recording = true;
        ScriptClickRecorder.wasDown = middleDown(Minecraft.getInstance());
    }

    public static void cancel()
    {
        ScriptClickRecorder.recording = false;
        ScriptClickRecorder.parent = null;
        ScriptClickRecorder.def = null;
        ScriptClickRecorder.nodeId = null;
        ScriptClickRecorder.wasDown = false;
    }

    public static boolean isRecording()
    {
        return ScriptClickRecorder.recording;
    }

    public static boolean tick(Minecraft mc)
    {
        if (!ScriptClickRecorder.recording)
        {
            return false;
        }

        if (mc == null || mc.player == null || mc.level == null)
        {
            cancel();
            return false;
        }

        if (mc.screen != null)
        {
            cancel();
            return false;
        }

        final boolean down = middleDown(mc);
        final boolean pressed = down && !ScriptClickRecorder.wasDown;
        ScriptClickRecorder.wasDown = down;

        if (!pressed || mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK)
        {
            return true;
        }

        final BlockHitResult hit = (BlockHitResult) mc.hitResult;
        final BlockPos pos = hit.getBlockPos();
        final BlockState state = mc.level.getBlockState(pos);
        final Direction face = hit.getDirection();
        final Vec3 location = hit.getLocation();
        final double px = Math.max(0.0D, Math.min(1.0D, location.x - pos.getX()));
        final double py = Math.max(0.0D, Math.min(1.0D, location.y - pos.getY()));
        final double pz = Math.max(0.0D, Math.min(1.0D, location.z - pos.getZ()));

        String facing = ScriptOps.blockProperty(state, "facing");

        if (facing.trim().isEmpty())
        {
            facing = ScriptOps.blockProperty(state, "axis");
        }

        final String standardFace = ScriptRot.toStandardFace(face.name().toLowerCase(Locale.ROOT), facing);
        final double[] standardPoint = ScriptRot.toStandardPoint(px, py, pz, facing);
        final ScriptDef.Node node = ScriptClickRecorder.def == null ? null : ScriptClickRecorder.def.node(ScriptClickRecorder.nodeId);

        if (node != null)
        {
            node.setParam("target", pos.getX() + " " + pos.getY() + " " + pos.getZ());
            node.setParam("face", standardFace.toUpperCase(Locale.ROOT));
            node.setParam("point", String.format(Locale.ROOT, "%.4f %.4f %.4f", standardPoint[0], standardPoint[1], standardPoint[2]));
            node.setParam("rot", "AUTO");
            ScriptStore.save(ScriptClickRecorder.def);
        }

        final Screen nextParent = ScriptClickRecorder.parent;
        final ScriptDef nextDef = ScriptClickRecorder.def;
        final String nextId = ScriptClickRecorder.nodeId;
        cancel();

        if (node != null && nextDef != null && nextId != null)
        {
            mc.player.displayClientMessage(Component.translatable("xcore.script.param.recorded"), true);
            mc.setScreen(new ScriptParamScreen(nextParent, nextDef, nextId));
        }

        return false;
    }

    private static boolean middleDown(Minecraft mc)
    {
        if (mc == null)
        {
            return false;
        }

        final long handle = mc.getWindow().getWindow();
        return GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
    }
}
