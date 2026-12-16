package com.maguet.armorcemcompat;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/**
 * La firma del ecosistema Maguet (16-dic, pedido de Enmanuel: «como Stellarity, pero by Maguet»). Al entrar a un mundo sale
 * UNA sola línea en el chat que nombra todos los mods de Maguet instalados, cada uno con su icono y su color, y la firma
 * en degradado: «✦ Auriel · ❖ Grieta del Ilusionista — by Maguet».
 * <p>
 * IGUAL EN TODOS LOS MODS DE MAGUET (se copia tal cual, cambiando solo el paquete). Cada mod se declara en su
 * fabric.mod.json con {@code "custom": {"maguet": {"nombre": "...", "color": "#RRGGBB", "icono": "✦"}}}. Se ponen de
 * acuerdo sin depender unos de otros: el primero que llega a la entrada toma la propiedad del sistema
 * {@value #SENAL} (la JVM es una sola) y firma por todos; los demás la ven tomada y callan. Al salir se suelta.
 */
public final class FirmaMaguet {

    /** La firma (cámbiese aquí y en todos los mods a la vez). */
    static final String FIRMA = "Maguet";
    /** Degradado de la firma: oro metálico (claro, oro, bronce y vuelve a brillar), una sola familia de color (16-dic). */
    private static final int[] DEGRADADO = {0xFFF0B8, 0xFFD36B, 0xE8B04A, 0xC98A2E, 0xF2C766};
    private static final String SENAL = "maguet.firma.dada";

    public static void registrar() {
        ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> {
            synchronized (System.getProperties()) {
                if (System.getProperty(SENAL) != null) return;
                System.setProperty(SENAL, "1");
            }
            Component linea = linea();
            if (linea != null) mc.execute(() -> mc.gui.getChat().addMessage(linea));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> System.clearProperty(SENAL));
    }

    private record Mod(String nombre, int color, String icono) {
    }

    static Component linea() {
        List<Mod> mods = new ArrayList<>();
        for (ModContainer m : FabricLoader.getInstance().getAllMods()) {
            CustomValue v = m.getMetadata().getCustomValue("maguet");
            if (v == null || v.getType() != CustomValue.CvType.OBJECT) continue;
            var o = v.getAsObject();
            String nombre = o.containsKey("nombre") ? o.get("nombre").getAsString() : m.getMetadata().getName();
            int color = 0xFFD36B;
            try {
                if (o.containsKey("color")) color = Integer.parseInt(o.get("color").getAsString().replace("#", ""), 16);
            } catch (Exception ignorado) {
            }
            String icono = o.containsKey("icono") ? o.get("icono").getAsString() : "✦";
            mods.add(new Mod(nombre, color, icono));
        }
        if (mods.isEmpty()) return null;
        mods.sort((a, b) -> a.nombre.compareToIgnoreCase(b.nombre));
        MutableComponent r = Component.empty();
        for (int i = 0; i < mods.size(); i++) {
            Mod m = mods.get(i);
            if (i > 0) r.append(Component.literal(" · ").withStyle(Style.EMPTY.withColor(0x6A6080)));
            r.append(Component.literal(m.icono + " ").withStyle(Style.EMPTY.withColor(m.color)));
            r.append(Component.literal(m.nombre).withStyle(Style.EMPTY.withColor(m.color).withBold(true)));
        }
        r.append(Component.literal("  — by ").withStyle(Style.EMPTY.withColor(0x8A8098).withItalic(true)));
        for (int i = 0; i < FIRMA.length(); i++) {
            int c = DEGRADADO[Math.min(DEGRADADO.length - 1, i * DEGRADADO.length / FIRMA.length())];
            r.append(Component.literal(String.valueOf(FIRMA.charAt(i))).withStyle(Style.EMPTY.withColor(c).withBold(true).withItalic(true)));
        }
        return r;
    }

    private FirmaMaguet() {
    }
}
