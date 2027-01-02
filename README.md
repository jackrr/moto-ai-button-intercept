# Moto AI button intercept

Barebones "accessibility" app to intercept presses of the Moto AI button.

Enables mapping button presses (single, double, or triple press; with
configurable tap window) to any one of:

- launching an installed app
- google search
- dictation (press to start, press again to stop; transcribed on-device with
  Parakeet TDT 0.6B v2 (English) via sherpa-onnx and inserted into the focused input, or
  copied to the clipboard if none; download the ~670 MB model from the main
  screen first)
- voice recorder (press to start, press again to stop; on save, speak the
  file name and press Done or the AI key, then it autosaves as WAV to `Recordings/` after 2s unless you
  re-record the name)

Phone open and phone closed (detected via the hinge angle sensor) have
separate mappings. Unset closed mappings fall back to the open mapping.

Tested on Moto Razr Ultra 2025.



## Install

Latest `main` build: <https://github.com/jackrr/moto-ai-button-intercept/releases/latest/download/aikey.apk>

Every pull request gets a comment with an install link for its build. All builds share one
signing key and app id, so each installs over the last.
