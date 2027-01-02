package com.maguet.armorcemcompat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Los adornos (armor trims) sobre la armadura de otros mods.
 *
 * Un pack de armadura 3D reemplaza también las texturas de los adornos por las suyas, hechas para su modelo (64×64, con
 * otro reparto). La armadura de un mod se dibuja con el molde de siempre (64×32), así que ese adorno cae descuadrado:
 * donde más se nota es en las mangas.
 *
 * La regla: el adorno tiene que tener la MISMA PROPORCIÓN que la textura de la armadura sobre la que va. Si no la tiene,
 * se busca en los packs de debajo (el último es Minecraft) la versión que sí, y se pinta con la paleta de su material,
 * igual que hace el juego al armar su atlas.
 */
public final class AdornosCompat {

    /** Qué hacer con un adorno. */
    public record Resultado(boolean igual, Identifier textura) {
        /** El del pack encaja: se dibuja como siempre. */
        public static final Resultado IGUAL = new Resultado(true, null);
        /** No encaja ni hay otro que encaje: mejor sin adorno que con manchas. */
        public static final Resultado OCULTAR = new Resultado(false, null);
    }

    private record Clave(Identifier base, EquipmentClientInfo.LayerType capa, ResourceKey<EquipmentAsset> equipo, ArmorTrim adorno) {}

    private static final Map<Clave, Resultado> RESULTADOS = new HashMap<>();
    private static final Map<Identifier, Identifier> TEXTURAS = new HashMap<>();
    /** sufijo del material («diamond», «gold_darker»…) → su paleta y la paleta de partida. */
    private static Map<String, Identifier[]> paletas;

    /** Se puede apagar con -Darmorcemcompat.sinAdornos=true (para comparar o si chocara con otro mod). */
    public static boolean activo = !Boolean.getBoolean("armorcemcompat.sinAdornos");

    private AdornosCompat() {}

    static void registrar() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.fromNamespaceAndPath(ArmorCemCompat.MOD_ID, "adornos");
            }

            @Override
            public void onResourceManagerReload(ResourceManager recursos) {
                var texturas = Minecraft.getInstance().getTextureManager();
                TEXTURAS.values().forEach(texturas::release);
                TEXTURAS.clear();
                RESULTADOS.clear();
                paletas = null;
            }
        });
    }

    /** @param base la textura de la armadura sobre la que va el adorno */
    public static Resultado resolver(Identifier base, EquipmentClientInfo.LayerType capa, ResourceKey<EquipmentAsset> equipo, ArmorTrim adorno) {
        if (!activo || capa != EquipmentClientInfo.LayerType.HUMANOID && capa != EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS) return Resultado.IGUAL;
        Clave clave = new Clave(base, capa, equipo, adorno);
        Resultado r = RESULTADOS.get(clave);
        if (r == null) {
            try {
                r = calcular(base, capa, equipo, adorno);
            } catch (Exception e) {
                ArmorCemCompat.LOGGER.warn("[ArmorCemCompat] no se pudo adaptar un adorno de armadura; se deja como estaba", e);
                r = Resultado.IGUAL;
            }
            RESULTADOS.put(clave, r);
        }
        return r;
    }

    private static Resultado calcular(Identifier base, EquipmentClientInfo.LayerType capa, ResourceKey<EquipmentAsset> equipo,
                                      ArmorTrim adorno) throws Exception {
        ResourceManager recursos = Minecraft.getInstance().getResourceManager();
        List<Resource> bases = recursos.getResourceStack(base);
        Identifier patron = adorno.pattern().value().assetId();
        Identifier archivo = patron.withPath(p -> "textures/" + capa.trimAssetPrefix() + "/" + p + ".png");
        List<Resource> adornos = recursos.getResourceStack(archivo);
        // Sin archivo (texturas generadas por otro mod): no se puede saber, no se toca.
        if (bases.isEmpty() || adornos.isEmpty()) return Resultado.IGUAL;

        float proporcion = proporcion(bases.getLast());
        float delAdorno = proporcion(adornos.getLast());
        if (proporcion == delAdorno) return Resultado.IGUAL;

        // De arriba hacia abajo: el primer pack cuyo adorno encaja con esta armadura.
        for (int i = adornos.size() - 2; i >= 0; i--) {
            if (proporcion(adornos.get(i)) != proporcion) continue;
            String sufijo = adorno.material().value().assets().assetId(equipo).suffix();
            Identifier textura = pintar(recursos, adornos.get(i), archivo, sufijo);
            return textura == null ? Resultado.OCULTAR : new Resultado(false, textura);
        }
        // Al revés: el pack cambió el molde de ESTA armadura y el adorno (de otro mod) es del molde viejo.
        for (int i = bases.size() - 2; i >= 0; i--) if (proporcion(bases.get(i)) == delAdorno) return Resultado.OCULTAR;
        return Resultado.IGUAL;
    }

    private static Identifier pintar(ResourceManager recursos, Resource dibujo, Identifier archivo, String sufijo) throws Exception {
        String nombre = archivo.getPath().substring("textures/".length(), archivo.getPath().length() - ".png".length());
        Identifier id = Identifier.fromNamespaceAndPath(ArmorCemCompat.MOD_ID, "adorno/" + archivo.getNamespace() + "/" + nombre + "_" + sufijo);
        if (TEXTURAS.containsKey(id)) return id;
        if (paletas == null) paletas = leerPaletas(recursos);
        Identifier[] paleta = paletas.get(sufijo);
        if (paleta == null) return null;

        int[] de = leerPaleta(recursos, paleta[0]), a = leerPaleta(recursos, paleta[1]);
        if (de.length != a.length) return null;
        Map<Integer, Integer> cambio = new HashMap<>();
        for (int i = 0; i < de.length; i++) if (de[i] >>> 24 != 0) cambio.put(de[i] & 0xFFFFFF, a[i]);

        NativeImage imagen;
        try (InputStream in = dibujo.open()) {
            imagen = NativeImage.read(in);
        }
        for (int y = 0; y < imagen.getHeight(); y++)
            for (int x = 0; x < imagen.getWidth(); x++) imagen.setPixel(x, y, color(imagen.getPixel(x, y), cambio));
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, imagen));
        TEXTURAS.put(id, id);
        return id;
    }

    /** Como el juego (PalettedPermutations): lo transparente queda vacío y lo que no está en la paleta, como venía. */
    static int color(int pixel, Map<Integer, Integer> cambio) {
        int alfa = pixel >>> 24;
        if (alfa == 0) return 0;
        Integer nuevo = cambio.get(pixel & 0xFFFFFF);
        if (nuevo == null) return pixel;
        return alfa * (nuevo >>> 24) / 255 << 24 | nuevo & 0xFFFFFF;
    }

    /** Las paletas declaradas en el atlas de adornos, las del juego y las de cada mod. */
    private static Map<String, Identifier[]> leerPaletas(ResourceManager recursos) {
        Map<String, Identifier[]> r = new HashMap<>();
        for (Resource atlas : recursos.getResourceStack(Identifier.withDefaultNamespace("atlases/armor_trims.json"))) {
            try (var lector = atlas.openAsReader()) {
                for (JsonElement e : JsonParser.parseReader(lector).getAsJsonObject().getAsJsonArray("sources")) {
                    JsonObject fuente = e.getAsJsonObject();
                    if (!fuente.has("palette_key") || !fuente.has("permutations")) continue;
                    Identifier de = Identifier.parse(fuente.get("palette_key").getAsString());
                    for (var p : fuente.getAsJsonObject("permutations").entrySet())
                        r.put(p.getKey(), new Identifier[]{de, Identifier.parse(p.getValue().getAsString())});
                }
            } catch (Exception e) {
                ArmorCemCompat.LOGGER.warn("[ArmorCemCompat] atlas de adornos ilegible en {}", atlas.sourcePackId());
            }
        }
        return r;
    }

    private static int[] leerPaleta(ResourceManager recursos, Identifier id) throws Exception {
        try (InputStream in = recursos.open(id.withPath(p -> "textures/" + p + ".png")); NativeImage imagen = NativeImage.read(in)) {
            return imagen.getPixels();
        }
    }

    private static float proporcion(Resource r) throws Exception {
        try (InputStream in = r.open(); NativeImage imagen = NativeImage.read(in)) {
            return (float) imagen.getWidth() / imagen.getHeight();
        }
    }
}
