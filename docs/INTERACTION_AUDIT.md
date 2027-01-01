# Interaction Audit

Inventory of visible interactive controls across KRYPT's current screens.
Status reflects code inspection vs actual device verification (`Device tested: No` across all screens until tested on a physical Android phone).

## HomeScreen
| Control | Position | Action | Persisted | Device tested |
| --- | --- | --- | --- | --- |
| Privacy shield pill | Top right | Opens `PrivacyDashboardScreen` | N/A | No |
| Search / address field | Center | Submits via `RustCoreBridge.parseInput` on `Go` or submit icon | N/A | No |
| Clear button | Search field end | Clears input text | N/A | No |
| Clipboard link chip | Below search field | Navigates directly to copied URL or dismisses | N/A | No |
| Shortcut tile | 4-col grid | Opens shortcut URL; long-press toggles edit mode | Yes (DataStore) | No |
| Add shortcut (`+`) | End of grid | Opens add-shortcut dialog with URL validation | Yes (DataStore) | No |
| Recently visited row | Below shortcuts | Opens historical URL | Read from DataStore | No |
| Home `KryptHoloButton` | Bottom dock left | Current screen indicator | N/A | No |
| Tabs button (badge) | Bottom dock | Opens `TabManagerScreen` | N/A | No |
| Private tab button | Bottom dock | Creates private tab | N/A | No |
| Bookmarks button | Bottom dock | Opens `LibraryScreen(BOOKMARKS)` | N/A | No |
| Settings button | Bottom dock | Opens `SettingsScreen` | N/A | No |

## BrowserScreen
| Control | Position | Action | Persisted | Device tested |
| --- | --- | --- | --- | --- |
| Home `KryptHoloButton` | Toolbar row 1 left | Returns to `HomeScreen` | N/A | No |
| Address pill | Toolbar row 1 center | Expands inline `KryptSearchField` with full URL | N/A | No |
| Reload / Stop button | Toolbar row 1 right | Calls `session.navigation.reload()` or `stop()` | N/A | No |
| Back / Forward | Toolbar row 2 | `goBack()` / `goForward()` (disabled when unavailable) | N/A | No |
| Bookmark toggle | Toolbar row 2 | Toggles bookmark in DataStore | Yes (DataStore) | No |
| Tabs button (badge) | Toolbar row 2 | Opens `TabManagerScreen` | N/A | No |
| Menu button | Toolbar row 2 right | Opens bottom sheet (New tab, Private tab, Privacy, Desktop site, Bookmarks, History, Share, External, Settings) | Desktop flag per tab | No |
| Error `Retry` / `Go back` | Full viewport overlay | Reloads failed URL or navigates back | N/A | No |

## TabManagerScreen
| Control | Position | Action | Persisted | Device tested |
| --- | --- | --- | --- | --- |
| `Tabs` / `Private` toggle | Top bar | Filters normal vs private tabs | No | No |
| Close overlay (`×`) | Top right | Dismisses tab manager | N/A | No |
| Search field | Below header | Filters tabs by title/URL | No | No |
| `Reopen` button | Recently closed bar | Restores last closed normal tab (never private) | No | No |
| Tab card | 2-col grid | Selects tab and attaches session | Session in memory | No |
| Tab close (`×`) | Card top right | Closes tab & disposes session | No | No |
| New tab `KryptHoloButton` | Bottom dock | Creates new tab in active mode | No | No |
| `Close all` | Bottom dock | Confirmation dialog, closes tabs in active mode | No | No |
| `Done` | Bottom dock | Dismisses tab manager | N/A | No |

## SettingsScreen (redesigned with custom KRYPT controls)
| Control | Section | Action | Persisted | Device tested |
| --- | --- | --- | --- | --- |
| AMOLED pure black toggle | Appearance | Switches background `#000000` vs `#050507` | Yes (DataStore) | No |
| Reduced motion toggle | Appearance | Disables spring/shimmer animations | Yes (DataStore) | No |
| Toolbar position segmented | Appearance | Moves toolbar bottom vs top | Yes (DataStore) | No |
| Home clock / Recently visited | Appearance | Toggles home sections | Yes (DataStore) | No |
| Privacy dashboard row | Privacy | Opens `PrivacyDashboardScreen` | N/A | No |
| Protection level segmented | Privacy | Strict / Standard / Off -> GeckoView ETP | Yes (DataStore) | No |
| Ad/Fingerprinter/Cryptominer/Social/Clear-on-exit | Privacy | Updates `PrivacySettings` -> GeckoView | Yes (DataStore) | No |
| Cookie policy dropdown | Privacy | Updates GeckoView `cookieBehavior` | Yes (DataStore) | No |
| HTTPS-only segmented | Privacy | Updates GeckoView `allowInsecureConnections` | Yes (DataStore) | No |
| DNS selector (`KryptHoloSelector`) | Privacy | Sets GeckoView `TRR_MODE_FIRST` / `OFF` | Yes (DataStore) | No |
| Site exception delete | Privacy | Removes host exception & updates engine | Yes (DataStore) | No |
| Search engine dropdown | Browser | Selects default search engine | Yes (DataStore) | No |
| Desktop site default toggle | Browser | Sets default desktop mode for new tabs | Yes (DataStore) | No |
| Clear browsing data row | Security | Opens `ClearBrowsingDataDialog` | Clears engine & history | No |

## PrivacyDashboardScreen & LibraryScreen
| Control | Screen | Action | Persisted | Device tested |
| --- | --- | --- | --- | --- |
| Site protection toggle | Privacy | Toggles site exception for active host | Yes (DataStore) | No |
| Clear browsing data / Privacy settings | Privacy | Opens dialog / navigates to Settings | Yes | No |
| Bookmarks / History segmented | Library | Switches tab view | No | No |
| Search field | Library | Filters bookmarks or history live | No | No |
| Sort toggle (`Recent` / `Title`) | Library | Sorts bookmarks | No | No |
| Item row / Delete (`×`) | Library | Opens URL or deletes item | Yes (DataStore) | No |
| Clear history | Library | Confirmation `KryptDialog`, wipes history | Yes (DataStore) | No |
