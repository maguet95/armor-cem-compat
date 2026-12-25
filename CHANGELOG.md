# Changelog

## 1.1.3 — 2026-12-25

**Los élitros con un peto de mod (Advanced Netherite…) dejan de verse rotos.**

- Con **Armored Elytra**, unos élitros con peto fusionado siguen siendo `minecraft:elytra`, así que desde la
  1.1.1 se les dejaba siempre el modelo 3D del pack. Con un peto de mod eso ponía su textura 64×32 sobre el
  modelo 64×64: brazos y pecho descuadrados. Ahora `armor_item` mira el peto que llevan dentro: si es de
  Minecraft, 3D del pack; si es de un mod, su forma normal. Sirve para cualquier mod de armaduras.

## 1.1.2 — 2026-12-04

**Sin el instante roto al cambiarse de armadura.**

- EMF guarda la variante de modelo de cada entidad y solo la vuelve a mirar cuando caduca
  (`modelUpdateFrequency`, «Average» por defecto). Con ese ajuste se veía un instante el modelo
  anterior (roto) al ponerse una pieza. Ahora, solo en las capas de armadura, se borra ese
  recuerdo antes de evaluar, y la regla `armor_item` manda en el mismo frame. Ya no hace falta
  poner EMF/ETF en «Instant».

## 1.1.1 — 2026-12-04

**Los élitros con armadura vuelven a verse bien.**

- Las 12 reglas de pecho ya no tratan los élitros como armadura de mod. Con **Armored Elytra**
  (`minecraft:elytra` con el peto fusionado) o **Netherite Plated Elytra**
  (`netherite_plated_elytra:*`) se queda el modelo 3D del pack, como sin este mod. Antes se les
  ponía la forma vanilla con la textura 3D y la armadura salía rota.

## 1.1.0 — 2026-09-04

**El pack de armadura ya no hay que modificarlo.**

- Añadido un **resource pack integrado** con las 48 reglas de compatibilidad, activado por
  defecto. El pack de armadura se instala tal cual, sin parchear.
- Instalación reducida a **un solo archivo** en `mods/`.
- El pack integrado es **desactivable**: si tu pack de armadura trae sus propias reglas, las
  nuestras las pisarían al ir por encima; apagándolo quedan las suyas y se conserva la
  propiedad `armor_item`, que siguen necesitando.

Ventaja principal: el pack de armadura se puede **actualizar desde Modrinth con normalidad**,
sin tener que volver a parchearlo en cada versión.

## 1.0.0 — 2026-09-04

Primera versión.

- Propiedad **`armor_item`** para los `.properties` de EMF/ETF, que lee la armadura equipada
  directamente de la entidad (sin NBT, sin caché). Admite comodines, varios patrones y
  negación con `!`.
- Mixin en `PropertiesRandomProvider.entityCanUpdate()` para desbloquear la re-evaluación de
  condiciones que dependen del equipo.
- Mixin en `HumanoidArmorLayer.getArmorModel()` para que el modelo de armadura refresque su
  variante en vivo — sin esto no se actualiza hasta pulsar F3+T.

Requería aplicar las reglas al pack de armadura a mano.
