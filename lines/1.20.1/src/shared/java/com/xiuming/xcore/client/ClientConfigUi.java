package com.xiuming.xcore.client;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.ConfigUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class ClientConfigUi implements ConfigUi
{

    public interface ScreenFactory
    {
        Screen create(ConfigStore store, String titleKey);
    }

    private static final long TOGGLE_DEBOUNCE_MS = 250L;

    private static long lastRequestMs = -1L;
    private static String lastOwner = "";
    private static boolean pendingOpen;

    private final ScreenFactory factory;

    public ClientConfigUi(ScreenFactory factory)
    {
        this.factory = factory;
    }

    @Override
    public boolean available()
    {
        return true;
    }

    @Override
    public void open(ConfigStore store, String titleKey)
    {
        if (store == null)
        {
            return;
        }

        final Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null)
        {
            return;
        }

        final String owner = store.schema() == null ? "" : String.valueOf(store.schema().ownerId());
        final long now = System.currentTimeMillis();

        if (pendingOpen && owner.equals(lastOwner) && now - lastRequestMs < TOGGLE_DEBOUNCE_MS)
        {
            return;
        }

        lastRequestMs = now;
        lastOwner = owner;
        pendingOpen = true;
        minecraft.execute(() -> {
            final Screen current = minecraft.screen;
            final boolean sameOwnerOpen = isConfigScreenOf(current, owner);

            if (sameOwnerOpen)
            {

                if (now - lastRequestMs < TOGGLE_DEBOUNCE_MS)
                {
                    pendingOpen = false;
                    return;
                }
                current.onClose();
                pendingOpen = false;
                lastRequestMs = -1L;
                lastOwner = "";
                return;
            }

            pendingOpen = false;
            minecraft.setScreen(this.factory.create(store, titleKey));
        });
    }

    private static boolean isConfigScreenOf(Screen screen, String owner)
    {
        if (!(screen instanceof ConfigScreenBase base) || base.store == null || base.store.schema() == null)
        {
            return false;
        }
        return owner.equals(String.valueOf(base.store.schema().ownerId()));
    }
}
