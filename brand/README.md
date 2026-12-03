# PlainTube brand assets

The mark is a play cut clean through a sheet of paper, on the blueberry the app's primary buttons already use. The hole is real: whatever sits behind the sheet shows through it, which is why the Android foreground layer works on its own and why the play can never fight its own background.

Everything here is flat. A VectorDrawable cannot carry a blurred shadow, and at launcher sizes the blur added nothing, so every surface draws the same shape instead of two slightly different ones. The turned corner is the only depth cue, and it survives to 36px.

## What is here

```text
brand/
├── mark/      the icon on its own, in every shape a surface asks for
├── wordmark/  PlainTube set in Bricolage Grotesque Bold, outlined
├── lockup/    mark plus wordmark, horizontal and stacked
├── github/    README header and the repo's social preview
└── store/     icon and feature graphic for a store listing
```

| File | Use |
|---|---|
| `mark/plaintube-mark.svg` | the square master, for any surface that applies its own mask |
| `mark/plaintube-mark-squircle.svg` | pre-masked to the app-icon shape, for docs |
| `mark/plaintube-mark-circle.svg` | pre-masked round, for avatars |
| `mark/plaintube-mark-sheet.svg` | the sheet alone, no ground, for use on your own colour |
| `mark/plaintube-mark-mono.svg` | white on transparent, for stencils |
| `wordmark/plaintube-wordmark.svg` | ink, on any light background |
| `wordmark/plaintube-wordmark-cream.svg` | on ink or any dark background |
| `wordmark/plaintube-wordmark-blueberry.svg` | one colour, brand blue |
| `lockup/plaintube-lockup.svg` | the default signature |
| `lockup/plaintube-lockup-tagline.svg` | with "The channels you chose, and nothing else." |
| `lockup/plaintube-lockup-dark.svg` | on ink |
| `lockup/plaintube-lockup-stacked.svg` | centred, for narrow spaces |
| `github/readme-header-light.png` | README header, transparent, for light backgrounds |
| `github/readme-header-dark.png` | the same with the type in cream, for dark |
| `github/social-preview.png` | the repo's social preview, 1280x640 |
| `store/icon.png` | the app icon for a store listing, 512x512 |
| `store/featureGraphic.png` | the banner for a store listing, 1024x500 |

The app icon itself is not here. It lives where Android expects it: `app/src/main/res/drawable/ic_launcher_{background,foreground,monochrome}.xml`, tied together by `app/src/main/res/mipmap-anydpi/ic_launcher.xml`.

## Colours

| Token | Hex | Where |
|---|---|---|
| blueberry | `#4F5BD5` | the primary, and the icon's ground |
| blueberry light | `#6E79EE` | the ground's top stop |
| blueberry deep | `#3B45B8` | the ground's bottom stop |
| paper | `#FFFAF3` | the sheet |
| paper shade | `#DDD2C6` | the turned corner |
| cream | `#FBF7F2` | pages, the app background |
| ink | `#221C17` | type |

## Type

Bricolage Grotesque Bold for the wordmark, at the app's own tracking of -0.02em, and Instrument Sans Medium for the tagline. Both are under the SIL Open Font License and both already ship with the app, so nothing new is bundled. Every SVG here carries outlines rather than text, so none of them depends on a font being installed.

## Rules

- Keep clear space around the lockup equal to a third of the mark's height.
- Let the ground show through the play. It is a hole, not a blue triangle; never fill or outline it.
- No drop shadow, glow or bevel. The turned corner is the only depth the mark has.
- Below 32px use the mark on its own, without the wordmark.
- Never paint a badge or a count onto the icon. Android draws its own notification dot, and a painted one competes with it.
- The wordmark is always Bricolage Grotesque Bold, never stretched or re-spaced.

The two headers are transparent, so they sit on whatever background GitHub is using rather than on a band of their own. They are exported at twice the width the README asks for, so they stay sharp on a high-density screen.

The website's share images, one for each page, are in `website/public/share/`. `bun run share-images` in `website/` draws them from the page titles, the lockup, the sheet and the site's own drawings of the app.

## Using the header in the README

```html
<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="brand/github/readme-header-dark.png">
    <img src="brand/github/readme-header-light.png" alt="PlainTube" width="560">
  </picture>
</p>
```
