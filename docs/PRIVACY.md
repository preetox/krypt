# Privacy Model and Limitations

KRYPT is built without accounts, advertising, or application telemetry.
Here is what is actually enforced today and what is not.

## What runs by default

- **Enhanced Tracking Protection (Strict)** via GeckoView `ContentBlocking`:
  blocks known cross-site trackers, analytics scripts, social trackers,
  fingerprinters, and cryptominers using Mozilla's built-in lists.
- **Cross-site cookie isolation** (`ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS` by
  default; configurable to block all third-party cookies, trackers only, or
  allow all).
- **HTTPS-only mode** enabled by default (`GeckoRuntimeSettings.HTTPS_ONLY`).
  Can be changed to private-only or off in Settings. Certificate errors are
  never bypassed automatically.
- **Real blocked counters**: counts shown on the home shield, toolbar, and
  Privacy Dashboard come strictly from GeckoView's
  `ContentBlocking.Delegate.onContentBlocked` callbacks. Private-tab events stay
  in an ephemeral in-memory map and never get mixed into normal totals.
- **Private tabs**: isolated via GeckoView private mode and excluded from
  KRYPT's saved history and recently-closed list.
- **Default search engine**: DuckDuckGo (changeable to Brave Search, Startpage,
  Mojeek, Kagi, or Google).

## What is still limited or not yet done

- **Ad blocking & GeckoView API boundary**: GeckoView's public Android Java API
  exposes `ContentBlocking` (Enhanced Tracking Protection, cookie isolation, Safe
  Browsing, and `ContentBlocking.Delegate.onContentBlocked` notifications) and
  `NavigationDelegate.onLoadRequest` (top-level navigations). It does **not**
  expose a generic synchronous subresource interception hook to Kotlin/Rust.
  Custom ad/tracker blocking on subresources requires either Mozilla's built-in
  lists or a bundled WebExtension using `webRequest.onBeforeRequest`. KRYPT's
  `:privacy:request-filter` module includes a domain rule parser and starter list,
  and the Rust `krypt-filter` crate is scaffolded for Step 3, but full EasyList
  subscription downloads and WebExtension request interception are **not**
  implemented yet. Do not assume full ad blocking is active today.
- **First-party ads**: ads served directly from the same domain as page content
  cannot be blocked reliably by domain filtering alone.
- **DNS-over-HTTPS (DoH)**: selecting Quad9, Cloudflare, Mullvad, or a valid
  `https://` custom resolver configures GeckoView's Trusted Recursive Resolver
  (`TRR_MODE_FIRST` with `trustedRecursiveResolverUri`). `TRR_MODE_FIRST` allows
  fallback on captive portals or restricted networks. DNS encryption only hides
  lookups from your local network/ISP in transit to the resolver; it does not
  replace tracker blocking. Default is `System` so KRYPT never silently sends
  DNS queries to an undisclosed provider.
- **Fingerprinting**: GeckoView provides tracking/fingerprinter list blocking,
  but browsers on Android remain partially fingerprintable by viewport, screen,
  GPU, and installed fonts. KRYPT does not apply random user-agent spoofing
  because that frequently breaks websites without reliably stopping fingerprinting.
- **Private browsing limits**: private mode clears local session state when
  closed. It does not hide your IP address or traffic from websites, local
  networks, or your internet provider.
- **No third-party audit**: KRYPT has not undergone an independent security or
  privacy audit.
