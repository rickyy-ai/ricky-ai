# Background Inline Command Fix V5

Fixed the background wake-word issue where `Hey Baby open WhatsApp` could be reduced to only `Hey Baby`.

## Root cause
`SpeechRecognizer.onPartialResults()` was calling `stopListening()` as soon as it saw the partial wake word. In background mode Android speech recognition can emit `hey baby` before the user finishes saying the command, so the command text was lost.

## Fix
The service now waits for the final `onResults()` result. The full utterance is then passed through `extractCommandAfterWakeWord()` and `processQuestion()`.

Examples:
- `Hey Baby open WhatsApp`
- `Hey Baby open YouTube`
- `Hey Baby call Rakesh`
- `Hey Baby send SMS to Rakesh saying I am coming`

This fixes command recognition/extraction. Android can still restrict launching another app from the background; for automatic background app launches, the required Display over other apps permission may need to be enabled on the phone.
