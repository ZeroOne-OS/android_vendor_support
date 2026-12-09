# ZeroOne font styles

Font files come from the AxionOS font pack. Each font keeps its original author's
license and copyright, as stored in the font's `name` table.

- `files/`: the font files, installed to `/product/fonts`.
- `fonts_customization.xml`: LineageOS' families (from `packages/overlays/Lineage/fonts/etc`)
  followed by one `zo-<id>` named family per style. It replaces Lineage's module, so copy
  their changes into the top part when merging LineageOS.
- `overlays/`: one font overlay per style (category `android.theme.customization.font`),
  listed in Wallpaper & style and ZeroOne Hub.

Not included: Google Sans Flex (already shipped by LineageOS), Roboto (system font) and the
Google Sans clock faces.
