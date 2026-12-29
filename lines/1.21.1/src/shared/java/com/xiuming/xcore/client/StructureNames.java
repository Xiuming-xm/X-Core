package com.xiuming.xcore.client;

final class StructureNames
{
    private static final java.util.Map<String, String> ZH = new java.util.HashMap<String, String>();

    static
    {
        ZH.put("ancient_city", "xcore.structure.ancient_city");
        ZH.put("bastion_remnant", "xcore.structure.bastion_remnant");
        ZH.put("buried_treasure", "xcore.structure.buried_treasure");
        ZH.put("desert_pyramid", "xcore.structure.desert_pyramid");
        ZH.put("end_city", "xcore.structure.end_city");
        ZH.put("fortress", "xcore.structure.fortress");
        ZH.put("igloo", "xcore.structure.igloo");
        ZH.put("jungle_pyramid", "xcore.structure.jungle_pyramid");
        ZH.put("mansion", "xcore.structure.mansion");
        ZH.put("mineshaft", "xcore.structure.mineshaft");
        ZH.put("mineshaft_mesa", "xcore.structure.mineshaft_mesa");
        ZH.put("monument", "xcore.structure.monument");
        ZH.put("nether_fossil", "xcore.structure.nether_fossil");
        ZH.put("ocean_ruin_cold", "xcore.structure.ocean_ruin_cold");
        ZH.put("ocean_ruin_warm", "xcore.structure.ocean_ruin_warm");
        ZH.put("pillager_outpost", "xcore.structure.pillager_outpost");
        ZH.put("ruined_portal", "xcore.structure.ruined_portal");
        ZH.put("ruined_portal_desert", "xcore.structure.ruined_portal_desert");
        ZH.put("ruined_portal_jungle", "xcore.structure.ruined_portal_jungle");
        ZH.put("ruined_portal_mountain", "xcore.structure.ruined_portal_mountain");
        ZH.put("ruined_portal_nether", "xcore.structure.ruined_portal_nether");
        ZH.put("ruined_portal_ocean", "xcore.structure.ruined_portal_ocean");
        ZH.put("ruined_portal_swamp", "xcore.structure.ruined_portal_swamp");
        ZH.put("shipwreck", "xcore.structure.shipwreck");
        ZH.put("shipwreck_beached", "xcore.structure.shipwreck_beached");
        ZH.put("stronghold", "xcore.structure.stronghold");
        ZH.put("swamp_hut", "xcore.structure.swamp_hut");
        ZH.put("trail_ruins", "xcore.structure.trail_ruins");
        ZH.put("trial_chambers", "xcore.structure.trial_chambers");
        ZH.put("village_desert", "xcore.structure.village_desert");
        ZH.put("village_plains", "xcore.structure.village_plains");
        ZH.put("village_savanna", "xcore.structure.village_savanna");
        ZH.put("village_snowy", "xcore.structure.village_snowy");
        ZH.put("village_taiga", "xcore.structure.village_taiga");
    }

    private StructureNames()
    {
    }

    static String zh(String namespace, String path)
    {
        return "minecraft".equals(namespace) && path != null ? com.xiuming.xcore.config.ConfigText.resolve(ZH.get(path)) : null;
    }
}
