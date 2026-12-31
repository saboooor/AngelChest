# Upstream bug audit

Reviewed open issues in `mfnalex/AngelChest` on 2026-10-18.

| Issue | Result |
| --- | --- |
| [#55](https://github.com/mfnalex/AngelChest/issues/55), [#54](https://github.com/mfnalex/AngelChest/issues/54) | Fixed fast-loot indexing when saved and current inventories have different lengths. Missing destination slots go into overflow; existing destination items remain intact. Preserve saved extra slots through YAML loading and preview editing. |
| [#38](https://github.com/mfnalex/AngelChest/issues/38) | Fixed the global PvP `-1` fallback when groups exist, and group fallback when both duration settings inherit. Explicit group duration and infinite duration remain supported. |
| [#47](https://github.com/mfnalex/AngelChest/issues/47) | Retry region-container initialization after WorldGuard enables rather than permanently disabling integration after early initialization. Handle worlds without a region manager. Needs verification on a server with WorldGuard. |
| [#37](https://github.com/mfnalex/AngelChest/issues/37) | Guard delayed offhand restoration against death, immediate respawn, disconnect, and unexpected item changes. The attached configuration enables `totem-of-undying-works-everywhere`, which uses this restoration path. Needs verification against the reported duplication on a server. |
| [#43](https://github.com/mfnalex/AngelChest/issues/43) | Already addressed by this fork's `EnumUtils`: non-enum Bukkit types use static-field lookup rather than Guava enum lookup. |
| [#48](https://github.com/mfnalex/AngelChest/issues/48) | Unresolved: no demonstrated armor-order error in capture, preview, persistence, or fast-loot mapping. Regression checks preserve boots-to-helmet order. Need reproducible before/after inventory contents and configuration to identify the reported switching. |
| [#44](https://github.com/mfnalex/AngelChest/issues/44) | Unresolved: the linked log at `https://api.mclo.gs/1/raw/rPaWN6g` returns HTTP 404. Need the exception and surrounding log to identify why the plugin disables. |

Issues #45 (Folia support) and #46 (additional placeholders) are feature requests.

## Validation

`InventoryMergeRegressionTest` runs through Maven Surefire with `mvn test
-Ppremium`. It covers shorter saved arrays, smaller destinations, occupied slots,
armor ordering, disabled auto-equip, and preview lootable slots.

After repairing the build, `mvn clean package` passed using JDK 25 and a writable
Maven dependency cache. Both premium and free jars were produced; the regression
test passed for both variants. Bytecode checks confirmed each jar contains the
correct premium gates and excludes server-provided Authlib classes.
`git diff --check` passes.

The build now uses the published Spigot API plus an explicit provided Authlib
dependency. Custom heads use Bukkit profiles, and configuration string joining
uses the Java standard library. In-server integration testing is still needed
for the reports noted above.
