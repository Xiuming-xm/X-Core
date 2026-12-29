package com.xiuming.xcore.gui;

public final class UiMetrics
{

    public static final int GRID = 4;
    public static final int HEADER_H = 44;
    public static final int FOOTER_H = 30;
    public static final int SIDEBAR_W = 176;

    public static final int RAIL_W = 56;
    public static final int COMPONENT_ROW_H = 48;
    public static final int DETAIL_ROW_H = 40;
    public static final int GROUP_HEADER_H = 24;
    public static final int CATEGORY_HEADER_H = 28;
    public static final int PANEL_RADIUS = 8;
    public static final int CARD_RADIUS = 6;
    public static final int CONTROL_RADIUS = 4;
    public static final int PADDING = 12;
    public static final int GAP = 8;
    public static final int SCROLLBAR_W = 4;

    public static final int SPLIT_MIN_WIDTH = 820;

    public static final int DRAWER_MIN_WIDTH = 560;
    public static final int MIN_LIST_W = 300;
    public static final int MAX_LIST_W = 392;
    public static final int MIN_DETAIL_W = 300;
    public static final int MAX_DETAIL_W = 460;
    public static final float LIST_RATIO = 0.36F;
    public static final float DETAIL_RATIO = 0.46F;
    public static final int DRAWER_RATIO_PERCENT = 70;

    public static final long HOLD_CONFIRM_MS = 500L;

    public enum Mode
    {

        SPLIT,

        DRAWER,

        FULLSCREEN
    }

    private UiMetrics()
    {
    }

    public static Mode modeFor(int contentW, boolean compactModal)
    {
        if (compactModal || contentW < DRAWER_MIN_WIDTH)
        {
            return Mode.FULLSCREEN;
        }

        return contentW < SPLIT_MIN_WIDTH ? Mode.DRAWER : Mode.SPLIT;
    }

    public static int listWidth(int contentW)
    {
        return clamp(Math.round(contentW * LIST_RATIO), MIN_LIST_W, MAX_LIST_W);
    }

    public static int detailWidth(int contentW)
    {
        return clamp(Math.round(contentW * DETAIL_RATIO), MIN_DETAIL_W, MAX_DETAIL_W);
    }

    public static int drawerWidth(int contentW)
    {
        final int raw = Math.round(contentW * DRAWER_RATIO_PERCENT / 100.0F);
        return Math.max(0, Math.min(contentW, Math.max(MIN_DETAIL_W, raw)));
    }

    public static int splitListWidth(int contentW, int gap)
    {
        final int detail = detailWidth(contentW);
        return Math.max(0, contentW - detail - Math.max(0, gap));
    }

    public static int snap4(int value)
    {
        return Math.round(value / (float) GRID) * GRID;
    }

    public static float snap4(float value)
    {
        return Math.round(value / (float) GRID) * GRID;
    }

    private static int clamp(int value, int min, int max)
    {
        return Math.max(min, Math.min(max, value));
    }
}
