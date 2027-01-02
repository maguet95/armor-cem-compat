package com.maguet.armorcemcompat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.maguet.armorcemcompat.AdornosCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** El adorno de la armadura se dibuja con una textura del mismo molde que la armadura (ver {@link AdornosCompat}). */
@Mixin(EquipmentLayerRenderer.class)
public class EquipmentLayerRendererMixin {

    @Shadow @Final private EquipmentAssetManager equipmentAssets;

    // require = 0: si una versión futura o un mod cambia esta llamada, el juego arranca igual (solo se pierde este arreglo).
    @WrapOperation(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"),
            require = 0)
    private void armorcemcompat$adornoDelMismoMolde(OrderedSubmitNodeCollector destino, Model<?> modelo, Object estado, PoseStack pose, RenderType tipo,
                                                    int luz, int capa, int color, TextureAtlasSprite sprite, int contorno,
                                                    ModelFeatureRenderer.CrumblingOverlay grietas, Operation<Void> original,
                                                    @Local(argsOnly = true) EquipmentClientInfo.LayerType tipoCapa,
                                                    @Local(argsOnly = true) ResourceKey<EquipmentAsset> equipo,
                                                    @Local(argsOnly = true) ItemStack pieza) {
        var adorno = sprite == null ? null : pieza.get(DataComponents.TRIM);
        if (adorno != null && Sheets.ARMOR_TRIMS_SHEET.equals(sprite.atlasLocation())) {
            var capas = this.equipmentAssets.get(equipo).getLayers(tipoCapa);
            if (!capas.isEmpty()) {
                var r = AdornosCompat.resolver(capas.getFirst().getTextureLocation(tipoCapa), tipoCapa, equipo, adorno);
                if (!r.igual()) {
                    if (r.textura() == null) return;
                    tipo = adorno.pattern().value().decal() ? RenderTypes.createArmorDecalCutoutNoCull(r.textura())
                            : RenderTypes.armorCutoutNoCull(r.textura());
                    sprite = null;
                }
            }
        }
        original.call(destino, modelo, estado, pose, tipo, luz, capa, color, sprite, contorno, grietas);
    }
}
