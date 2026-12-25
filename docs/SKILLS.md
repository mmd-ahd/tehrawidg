# Skills used

Official skills come from [android/skills](https://github.com/android/skills) at commit `8e780adf` (Apache-2.0), copied into `.claude/skills/`. Their scripts were read before installing.

| Skill | Source | Phase | Status |
|---|---|---|---|
| glance-appwidget-updates-and-memory | android/skills | 1-3, 5, 6 | New |
| glance-canonical-layouts | android/skills | 3, 5 | New |
| agp-9-upgrade (AGP 9 with built-in Kotlin and KSP) | android/skills, extra | 2 | New |
| android-cli | android/skills | 2-7 | New |
| testing-setup | android/skills | 2, 7 | New |
| navigation-3, edge-to-edge, adaptive | android/skills | 4-6 | New |
| jetpack-compose-performance, android-profiler | android/skills | 6 | New |
| anr-audit-and-fix (widget receivers have a short time limit) | android/skills, extra | 6 | New |
| android-intent-security, android-permissions-security | android/skills | 4, 7 | New |
| r8-analyzer, play-policy-insights | android/skills | 7 | New |
| ui-ux-pro-max, design:ux-copy, design:design-critique | already on this machine | 1, 4-6 | Installed |
| design:accessibility-review | already on this machine | 6 | Installed |
| open-ui (reference only) | already on this machine | 4 | Installed |
| code-review, simplify, security-review | built in | 2-7 | Installed |

Notes

- `android-profiler` downloads Google's `trace_processor` (checksum-pinned) the first time it runs.
- `play-policy-insights` reads public Play Store pages for the package name; it uploads nothing.
- `glance-canonical-layouts` suggests Glance 1.3 alpha for snap scrolling. We don't use that part: no alphas in the release.
- Loaded in Phase 4: ui-ux-pro-max, navigation-3, adaptive, android-intent-security, glance-appwidget-updates-and-memory, design:ux-copy and design:design-critique.
- Loaded in Phase 6: design:accessibility-review, jetpack-compose-performance, android-profiler, anr-audit-and-fix and edge-to-edge.
- Loaded in Phase 7: r8-analyzer and android-permissions-security. testing-setup and android-intent-security were loaded earlier and used again. play-policy-insights was not used, because the app is published on GitHub only.
- The skill search command needs the Android CLI, which is not installed yet. The gap check was done on the repo's full list instead.
