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

`InventoryMergeRegressionTest` is a standalone Java test entry point. Run it with
`java -ea` and the compiled main/test classes and project dependencies on the
classpath. It covers shorter saved arrays, smaller destinations, occupied slots,
armor ordering, disabled auto-equip, and preview lootable slots.

The focused checks were compiled and run using cached dependencies. The inventory merge, preview, and WorldGuard changes were also compiled with
`javac` using the cached dependency jars. Full source compilation was attempted,
but did not pass because of the dependency/API problems below.
`git diff --check` passes.

Full Maven validation is blocked by the unavailable cached
`org.spigotmc:spigot:26.2-R0.1-SNAPSHOT` server dependency. An attempted full
compilation using all cached jars also encounters existing API mismatches in
`ConfigDumper` (`GameRule.ENTITY_DROPS`) and `HeadCreator` (Authlib record
accessors). These checks do not substitute for in-server integration testing.
