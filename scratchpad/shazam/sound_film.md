Filming with the real game sound, silently: run/sztouch.flag holding "sound", then
`ALSOFT_CONF=<ini> ALSOFT_DRIVERS=wave ./gradlew runClient`. The ini: `[general] drivers = wave, sample-type = float32, channels = stereo`
and `[wave] file = <C:/.../game.wav>` (one setting per line). The WAV starts at its creation time; the harness logs the wall clock of each
recording, so the difference is the `-ss` offset for ffmpeg. Master volume is 5 %: add about 24 dB.
