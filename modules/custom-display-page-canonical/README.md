# display-page-canonical

OSGi module for Liferay DXP 2026.q1 that removes the display page URL
separator from the `canonical`, `hreflang` (`alternate`) and `og:url` tags of
object display pages.

```
/web/guest/product/my-product  ->  canonical  /web/guest/my-product
```

## How it works

`DisplayPageCanonicalLayoutSEOLinkManager` wraps Liferay's
`LayoutSEOLinkManager`, the service `OpenGraphTopHeadDynamicInclude` uses to
render the canonical, hreflang and og:url tags. It always delegates to the
original service. On display pages it removes the first configured separator
it finds in the `href`. It doesn't query the database and doesn't copy any
Liferay code.

## Installation

### 1. Module deployment

```
blade gw deploy
```

### 2. `.config` file (required)

Without this step the module has no effect: Liferay keeps using its own
`LayoutSEOLinkManager`.

A file must be created in the bundle's `osgi/configs` folder (or in
`configs/<environment>/osgi/configs` in the workspace) with **exactly** this
name:

```
com.liferay.layout.seo.web.internal.configuration.LayoutSEODynamicRenderingConfiguration.config
```

and this content:

```
_layoutSEOLinkManager.target="(component.name=com.custom.display.page.canonical.seo.manager.DisplayPageCanonicalLayoutSEOLinkManager)"
```

It's applied on the fly, without a restart.

- The file name must be the `configurationPid` of
  `OpenGraphTopHeadDynamicInclude`. A file named after the component
  (`...OpenGraphTopHeadDynamicInclude.config`) is ignored.
- If the file is in place but the module isn't deployed, the reference stays
  unsatisfied. Liferay then stops rendering the canonical, hreflang and
  og:url tags.
- If the SEO "Dynamic Rendering" configuration is saved from the UI, the
  `_layoutSEOLinkManager.target` property must still be in the file.
- After a Liferay upgrade, the component and its `_layoutSEOLinkManager`
  field must still have the same names.

Verification in the Gogo shell:

```
scr:info com.liferay.layout.seo.web.internal.servlet.taglib.OpenGraphTopHeadDynamicInclude
```

`_layoutSEOLinkManager.target` must appear under *Component Configuration
Properties*, and the `_layoutSEOLinkManager` reference must be bound
(*Bound to*) to the `com.liferay.display.page.canonical` bundle.

### 3. Instance configuration

*Instance Settings > Pages > Display Page Canonical URL*:

- **Enabled**: on.
- **Friendly URL Separators**: one entry per display page URL separator to be
  removed (e.g. `product`).

## Notes

- Liferay only renders the canonical, hreflang and og:url tags for **guest**
  users (not signed in), so testing requires a private browsing window.
- The sitemap (`/sitemap.xml`) doesn't use this service, so it still shows
  the display page URL.
- The resulting canonical URL must resolve (through Apache, a redirect, etc.)
  to be meaningful for search engines.
