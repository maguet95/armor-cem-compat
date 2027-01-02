package com.maguet.armorcemcompat.pruebas;

import com.maguet.armorcemcompat.AdornosCompat;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

/** Todos los adornos con todos los materiales sobre armadura de Minecraft y de un mod, con el pack 3D puesto; y capturas. */
public final class CapturasAdornos implements FabricClientGameTest {

    private static final String PACK = "file/Just3dArmors.zip";

    @Override
    public void runTest(ClientGameTestContext c) {
        packs(c, true);

        try (TestSingleplayerContext mundo = c.worldBuilder().setUseConsistentSettings(true).create()) {
            var s = mundo.getServer();
            mundo.getClientWorld().waitForChunksRender();
            for (String o : new String[]{"gamerule advance_time false", "time set 6000", "gamemode creative @p", "tp @p 0.5 -60 6.5 180 8"}) s.runCommand(o);

            String fallos = c.computeOnClient(mc -> {
                StringBuilder mal = new StringBuilder();
                var reg = mc.level.registryAccess();
                var delMod = ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.parse("advancednetherite:netherite_gold"));
                int n = 0;
                for (var p : reg.lookupOrThrow(Registries.TRIM_PATTERN).listElements().toList())
                    for (var m : reg.lookupOrThrow(Registries.TRIM_MATERIAL).listElements().toList())
                        for (var capa : new EquipmentClientInfo.LayerType[]{EquipmentClientInfo.LayerType.HUMANOID, EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS}) {
                            var a = new ArmorTrim(m, p);
                            String dir = "textures/entity/equipment/" + capa.getSerializedName() + "/";
                            var vanilla = AdornosCompat.resolver(Identifier.parse("minecraft:" + dir + "diamond.png"), capa, EquipmentAssets.DIAMOND, a);
                            var mod = AdornosCompat.resolver(Identifier.parse("advancednetherite:" + dir + "netherite_gold.png"), capa, delMod, a);
                            n++;
                            if (!vanilla.igual()) mal.append("vanilla ").append(p.key().identifier()).append('\n');
                            if (mod.igual() || mod.textura() == null) mal.append("mod ").append(p.key().identifier()).append(' ').append(m.key().identifier()).append('\n');
                        }
                System.out.println("[PRUEBA] combinaciones: " + n + ", fallos: " + mal.toString().lines().count());
                return mal.toString();
            });

            c.runOnClient(mc -> {
                mc.options.hideGui = true;
                mc.options.bobView().set(false);
            });
            String[] mods = {"advancednetherite:netherite_gold", "advancednetherite:netherite_diamond", "advancednetherite:netherite_iron", "minecraft:diamond"};
            // Cada toma: juego sin pack 3D (la referencia), pack 3D con la versión anterior, pack 3D con el arreglo.
            for (String toma : new String[]{"1-sin-pack", "2-antes", "3-ahora"}) {
                AdornosCompat.activo = !toma.equals("2-antes");
                packs(c, !toma.equals("1-sin-pack"));
                for (String[] ad : new String[][]{{"nada", ""}, {"silence", "iron"}, {"flow", "redstone"}, {"vex", "emerald"}}) {
                    s.runCommand("kill @e[type=!player]");
                    s.runCommand("tp @p 0.5 -60 4.0 180 12");
                    c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                    c.waitTicks(25);
                    for (int i = 0; i < mods.length; i++)
                        s.runCommand("summon armor_stand " + (-1.45 + i * 1.3) + " -60 1.2 {ShowArms:1b,NoBasePlate:1b,equipment:{" + equipo(mods[i], ad) + "}}");
                    c.waitTicks(25);
                    c.takeScreenshot(toma + "-" + ad[0]);
                }
                s.runCommand("kill @e[type=!player]");
                for (String[] h : PIEZAS)
                    s.runCommand("item replace entity @p armor." + h[0] + " with advancednetherite:netherite_gold_" + h[1] + "[trim={pattern:\"minecraft:silence\",material:\"minecraft:iron\"}]");
                c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
                // Contra una pared, la cámara queda cerca del jugador.
                s.runCommand("fill -2 -60 1 3 -57 1 stone");
                c.waitTicks(25);
                c.takeScreenshot(toma + "-jugador");
                s.runCommand("fill -2 -60 1 3 -57 1 air");
                s.runCommand("clear @p");
            }
            AdornosCompat.activo = true;
            if (!fallos.isEmpty()) throw new AssertionError("adornos mal resueltos:\n" + fallos);
        }
    }

    private static final String[][] PIEZAS = {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}};

    private static String equipo(String material, String[] adorno) {
        String eq = "";
        for (String[] h : PIEZAS) {
            String trim = adorno[1].isEmpty() ? "" : ",components:{\"minecraft:trim\":{pattern:\"minecraft:" + adorno[0] + "\",material:\"minecraft:" + adorno[1] + "\"}}";
            eq += (eq.isEmpty() ? "" : ",") + h[0] + ":{id:\"" + material + "_" + h[1] + "\",count:1" + trim + "}";
        }
        return eq;
    }

    private static void packs(ClientGameTestContext c, boolean pack3d) {
        c.runOnClient(mc -> {
            var packs = mc.getResourcePackRepository();
            packs.reload();
            var l = new java.util.ArrayList<>(packs.getSelectedIds());
            l.remove("armorcemcompat:compat");
            l.remove(PACK);
            if (pack3d) l.add(PACK);
            l.add("armorcemcompat:compat");
            packs.setSelected(l);
            if (packs.getSelectedIds().contains(PACK) != pack3d) throw new AssertionError("pack 3D: " + packs.getAvailableIds());
        });
        var recarga = c.computeOnClient(net.minecraft.client.Minecraft::reloadResourcePacks);
        c.waitFor(mc -> recarga.isDone() && mc.getOverlay() == null, 2400);
        c.waitTicks(20);
    }
}
