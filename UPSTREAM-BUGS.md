# Upstream bug audit

Reviewed open issues in `mfnalex/AngelChest` on 2026-10-18.

| Issue | Result |
| --- | --- |
| [#55](https://github.com/mfnalex/AngelChest/issues/55), [#54](https://github.com/mfnalex/AngelChest/issues/54) | Fast loot matches available slots first and tries normal storage for displaced items. Unaccepted stacks stay in their chest slots for later attempts. The loader and preview preserve extra saved slots and legacy overflow. |
| [#38](https://github.com/mfnalex/AngelChest/issues/38) | Fixed the global PvP `-1` fallback when groups exist, and group fallback when both duration settings inherit. Explicit group duration and infinite duration remain supported. |
| [#47](https://github.com/mfnalex/AngelChest/issues/47) | Retry region-container initialization after WorldGuard enables rather than permanently disabling integration after early initialization. Handle worlds without a region manager. Needs verification on a server with WorldGuard. |
| [#37](https://github.com/mfnalex/AngelChest/issues/37) | Guard delayed offhand restoration against death, immediate respawn, disconnect, and unexpected item changes. The attached configuration enables `totem-of-undying-works-everywhere`, which uses this restoration path. Needs verification against the reported duplication on a server. |
| [#43](https://github.com/mfnalex/AngelChest/issues/43) | Already addressed by this fork's `EnumUtils`: non-enum Bukkit types use static-field lookup rather than Guava enum lookup. |
| [#48](https://github.com/mfnalex/AngelChest/issues/48) | Unresolved: no demonstrated armor-order error in capture, preview, persistence, or fast-loot mapping. Regression checks preserve boots-to-helmet order. Need reproducible before/after inventory contents and configuration to identify the reported switching. |
| [#44](https://github.com/mfnalex/AngelChest/issues/44) | Unresolved: the linked log at `https://api.mclo.gs/1/raw/rPaWN6g` returns HTTP 404. Need the exception and surrounding log to identify why the plugin disables. |

Issues #45 (Folia support) and #46 (additional placeholders) are feature requests.

## Death chest recovery

Run `mvn test -Pfree` with JDK 25. Once the dependencies are cached,
`mvn --offline verify -Pfree` also checks packaging. The tests use simulated
Bukkit inventories, worlds and scheduler callbacks, plus temporary files for
save, reload and interrupted-write checks. They do not start a server.

If a save fails, the plugin logs the error and keeps that chest active
during a configuration reload. Resolve write errors before shutting down.
A failed write cannot preserve in-memory changes across a server restart.

Within `angelchests/`, completed saves use the configured filename or the
chest UUID if another save occupies that name. The loader retries files
in `shadow/` and keeps duplicate snapshots of active chests under
`.duplicates/` for manual inspection. Files in `.pending/` may be incomplete
and are excluded from automatic loading.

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
