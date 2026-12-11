# Bifrost Travel server lag, before/after (v0.18.5)
Integrated server, fresh normal world, render/view distance 2, desktop PC with other test JVMs running.
Interval = wall time between server tick starts (50 ms = healthy). callMs = time the travel call itself froze the server.

## Before (old code)
```
idle                           ticks=200 callMs=0 firstIntervalsMax=50ms maxInterval=51ms intervals>100ms=0 totalStall=17ms avgTickWork=3.9ms maxTickWork=10ms chunks 961->961
  (bifrost_near_80_blocks result OK)
bifrost_near_80_blocks         ticks=299 callMs=541 firstIntervalsMax=547ms maxInterval=547ms intervals>100ms=1 totalStall=647ms avgTickWork=5.3ms maxTickWork=46ms chunks 961->1077
  (bifrost_far_ungenerated_A result OK)
bifrost_far_ungenerated_A      ticks=599 callMs=3834 firstIntervalsMax=3841ms maxInterval=3841ms intervals>100ms=3 totalStall=5113ms avgTickWork=6.4ms maxTickWork=849ms chunks 1077->1802
vanilla_tp_far_ungenerated     ticks=599 callMs=0 firstIntervalsMax=2972ms maxInterval=2972ms intervals>100ms=1 totalStall=2995ms avgTickWork=4.1ms maxTickWork=50ms chunks 1802->1802
  (bifrost_far_ungenerated_B result OK)
bifrost_far_ungenerated_B      ticks=599 callMs=1332 firstIntervalsMax=1335ms maxInterval=46564ms intervals>100ms=2 totalStall=47955ms avgTickWork=82.3ms maxTickWork=46564ms chunks 1802->1802
  (bifrost_revisit_A_generated result OK)
bifrost_revisit_A_generated    ticks=599 callMs=133 firstIntervalsMax=136ms maxInterval=17635ms intervals>100ms=3 totalStall=17852ms avgTickWork=33.0ms maxTickWork=17635ms chunks 1802->1802
```
Stack of the 46 s / 17 s freezes: ServerPlayer.travel -> Entity.move -> collectColliders -> BlockCollisions over the whole jump distance.

## After
```
idle                           ticks=200 callMs=0 firstIntervalsMax=50ms maxInterval=51ms intervals>100ms=0 totalStall=19ms avgTickWork=5.3ms maxTickWork=40ms chunks 961->961
  (bifrost_near_80_blocks result OK)
bifrost_near_80_blocks         ticks=299 callMs=6 firstIntervalsMax=51ms maxInterval=97ms intervals>100ms=0 totalStall=205ms avgTickWork=5.4ms maxTickWork=56ms chunks 961->1077
  (bifrost_far_ungenerated_A result OK)
bifrost_far_ungenerated_A      ticks=599 callMs=0 firstIntervalsMax=51ms maxInterval=785ms intervals>100ms=1 totalStall=1058ms avgTickWork=5.5ms maxTickWork=780ms chunks 1077->1802
vanilla_tp_far_ungenerated     ticks=599 callMs=0 firstIntervalsMax=2575ms maxInterval=2575ms intervals>100ms=1 totalStall=2710ms avgTickWork=4.4ms maxTickWork=56ms chunks 1802->1802
  (bifrost_far_ungenerated_B result OK)
bifrost_far_ungenerated_B      ticks=599 callMs=0 firstIntervalsMax=50ms maxInterval=128ms intervals>100ms=3 totalStall=585ms avgTickWork=4.6ms maxTickWork=102ms chunks 1802->1802
  (bifrost_revisit_A_generated result OK)
bifrost_revisit_A_generated    ticks=599 callMs=0 firstIntervalsMax=55ms maxInterval=128ms intervals>100ms=2 totalStall=319ms avgTickWork=3.7ms maxTickWork=63ms chunks 1802->1802
```
