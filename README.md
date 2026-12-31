# Py — Flagship

Pitch-black flagship Android agent by Gyan. Animated glass orb (idle breathing,
listening ripple, executing pulse), liquid-glass lens dock, glass chat bar,
Origin Island live pill, rounded-triangle arrow cursor overlay with bezier
movement, tap ripple and trail.

- Voice (tap-to-listen) and text commands. Py answers with short synthesized
  chimes only — it never speaks sentences (no TTS).
- BYOK AI planner: Google Gemini, Groq, OpenRouter. Keys are entered in the
  app only and stored encrypted with an Android Keystore key. Without a key
  the planner is honestly NOT CONFIGURED; local commands (open app, back,
  home, scroll, flashlight, volume) still work.
- Accessibility screen control: tap, long-press, scroll, type, open app,
  back, home, recents. Py pauses before payment, OTP, password, PIN and
  delete screens and hands control back.
- Wake word: NOT CONFIGURED (no free on-device engine bundled). Tap the orb
  or the waveform to listen.
- Permanent signing via CI secrets; the workflow fails hard without them.

Build: GitHub Actions workflow `build-apk.yml` (Gradle on the runner).
