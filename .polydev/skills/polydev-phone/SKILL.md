---
name: polydev-phone
description: Use when building or changing a page, UI, game or choosing dependencies in a PolyDev project. The user works on a phone: the preview is a small touch WebView and the code runs in a small Linux sandbox. Covers 360 px layouts, touch, on-screen keyboard, performance, Cyrillic text and dependencies that work there.
---

# Building for a phone

The person who asked is on a phone. They look at the result in a narrow touch preview, type on a screen keyboard and their device has little memory. Make the first version good for that.

## Layout (design at 360 px wide first)

- Start from a 360 px column, then widen with `min-width` media queries or `flex-wrap`/`grid auto-fit`. Never the other way round.
- The page must not scroll sideways. Give images and media `max-width: 100%`, flex children that hold long text `min-width: 0`, wrap long words (`overflow-wrap: anywhere`), and put a wide table in its own `overflow-x: auto` box (or turn rows into cards).
- Full-screen areas use `100dvh` (or `min-height: 100dvh`), not `100vh`: the mobile browser bar changes the real height.
- Keep `<meta name="viewport" content="width=device-width, initial-scale=1.0">`. For bars at the screen edge add `viewport-fit=cover` and `padding-bottom: env(safe-area-inset-bottom)`.
- A fixed bottom bar or sticky header must not cover the content: add the same padding to the page.
- Text at least 14 px; inputs at least 16 px (smaller text makes the page zoom when a field gets focus).

## Touch

- Every tappable thing is at least 44x44 px with space between neighbours. A small icon gets padding, not a bigger icon.
- Hover is an extra, never the only way: put hover styles in `@media (hover: hover)`, give the same information on tap, and show `:active` feedback.
- No right click, no keyboard shortcuts as the only path, no drag-and-drop without a tap alternative. Use pointer events (`pointerdown`/`pointermove`) for dragging and `touch-action` to say what the browser must not scroll.
- Avoid `alert()`/`confirm()`/`prompt()` and `window.open`: build the dialog in the page. Links to other sites should open in the same view or be clearly marked.
- Forms: the right `type` and `inputmode` (`email`, `tel`, `numeric`), `autocomplete`, `enterkeyhint`. When the keyboard opens, the focused field must stay visible (do not lock the page height to `100vh`).

## Performance (the WebView and the phone have far less headroom than a laptop)

- Animate only `transform` and `opacity`. Avoid big `blur()`/`backdrop-filter`, huge shadows and many layers.
- Hundreds of DOM nodes slow a phone down: paginate, lazy-load or virtualize long lists. Give images a size and `loading="lazy"`.
- Canvas and games: size the canvas to the viewport, cap `devicePixelRatio` at 2, drive the loop with `requestAnimationFrame`, and stop it when the page is hidden. No autoplaying heavy video.
- Respect `prefers-reduced-motion` and `prefers-color-scheme` (many phones are in dark mode).

## Text and language

- The user may write in Russian or Uzbek. Use a font stack that has Cyrillic (`system-ui, sans-serif`). If you load Google Fonts, request the `cyrillic` (and `latin-ext` for Uzbek) subset, otherwise the text falls back to a different font.
- Put the page text in the user's language and set `<html lang="...">`.
- A slug or an id made from Cyrillic text can come out empty: transliterate it or use a numeric id.

## Dependencies in the sandbox (Alpine Linux, PRoot, little RAM)

- Fewer dependencies, smaller install. A plain HTML/CSS/JS page needs no build step at all.
- Prefer pure-JavaScript packages. A package that compiles native code (`node-gyp`) is slow or fails here: use `bcryptjs` instead of `bcrypt`, `sass` instead of `node-sass`, and do not rely on `sharp`.
- Do not start heavy background services (a database server, a second dev server) unless the task needs them. SQLite is enough for a prototype.
- Installs and builds take long on a phone: run them once, with the dedicated tools, and do not repeat them to "double check".

## Before you say it is done

Load the page with `check_preview`, then think through the 360 px view yourself: can a thumb reach every control, is anything cut off, does the keyboard cover the field being typed in?
