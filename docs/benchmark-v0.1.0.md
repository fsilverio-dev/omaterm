# v0.1.0 benchmark

Measurements of a v0.1.0 development build, compared with the OMA-001 baseline. They are a **preliminary record, and do not
show that OmaTerm is faster or uses less memory than upstream**. See the [limitations](#limitations).

The baseline log records commit `261921ba`, which only adds documentation to the upstream source. The v0.1.0 log was
recorded on 2026-12-30 and does not record a commit. It is from before any change to the welcome message (OMA-002E).

## Cold startup

`TotalTime` reported by the Android activity manager, in milliseconds. All launches were reported as `COLD`.

| Build | Run 1 | Run 2 | Run 3 | Median | Mean |
| --- | --- | --- | --- | --- | --- |
| Baseline | 1541 | 1241 | 1319 | 1319 | 1367 |
| v0.1.0 | 904 | 1131 | 1102 | 1102 | 1046 |

## Memory

One `meminfo` snapshot for each build, in kB.

| Metric | Baseline | v0.1.0 |
| --- | --- | --- |
| Total PSS | 69334 | 59316 |
| Total RSS | 213360 | 202500 |
| Java heap (PSS) | 14000 | 13276 |
| Native heap (PSS) | 18788 | 11704 |
| Views | 60 | 34 |

## Debug APK size

Rounded sizes from the v0.1.0 log. It has no baseline sizes to compare with.

| ABI | Size |
| --- | --- |
| arm64-v8a | 40M |
| armeabi-v7a | 36M |
| x86 | 39M |
| x86_64 | 39M |
| universal | 126M |

## Limitations

- **Small sample:** three launches and one memory snapshot for each build. The baseline launches alone differ by 300 ms.
- **Different app states:** the view counts differ (60 and 34), so the memory snapshots were probably not taken on the same
  screen or at the same point. The memory difference cannot be attributed to OmaTerm.
- **Unknown conditions:** the logs do not record the device or emulator, Android version, ABI, number of sessions, or
  temperature. It is not known whether both builds ran under the same conditions.
- **Debug builds:** the v0.1.0 APKs are debug builds, and the baseline log does not record its build type. Release builds
  are minified, so their size and startup can differ.
- **Startup only covers the activity:** `TotalTime` does not include the time until the shell prompt is shown, or the
  first-launch bootstrap installation.
- **Not measured:** input latency, scrolling, battery use, and memory over time or with several sessions.

Before making a performance claim, repeat both builds on the same physical device, with the same state and more launches,
and record the commit, build type, device and Android version.
