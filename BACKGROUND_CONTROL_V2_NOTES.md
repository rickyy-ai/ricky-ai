# Rickyy Voice Assistant - Background Control v2

## Added
- Background app launching support through user-granted **Display over other apps** special access.
- Voice service is primed while the Activity is visible, which is safer for microphone foreground-service restrictions on modern Android.
- Direct contact calling with `ACTION_CALL` + `CALL_PHONE`.
- Call cut/end command using `TelecomManager.endCall()` on supported Android versions + `ANSWER_PHONE_CALLS`.
- Direct SMS to a saved contact using `SmsManager` + `SEND_SMS`.
- More Telugu-English command variants for calls, SMS, WhatsApp, and generic app opening.
- Background command failures now return false when Android background-activity permission is missing instead of pretending the app opened.

## One-time setup
1. Open Rickyy AI once.
2. Allow Microphone, Notifications, Contacts, Phone, SMS, Camera (as needed).
3. On **Display over other apps**, enable Rickyy AI. This is what lets a wake-word command bring another app to the foreground while Rickyy itself is backgrounded.
4. Keep the Rickyy foreground-service notification enabled.

## Example commands
- `Hey Baby` -> `open YouTube`
- `Hey Baby` -> `Telegram open cheai`
- `Hey Baby` -> `call Rakesh`
- `Hey Baby` -> `Rakesh ki call cheai`
- `Hey Baby` -> `cut call`
- `Hey Baby` -> `send SMS to Rakesh saying I am coming`
- `Hey Baby` -> `Rakesh ki SMS send cheai I am coming`
- `Hey Baby` -> `send WhatsApp to Rakesh saying I am coming`
- `Hey Baby` -> `close app` (goes Home; Android does not allow normal apps to force-stop arbitrary apps)

## WhatsApp limitation
Official WhatsApp click-to-chat can open the selected contact with the message pre-filled. It does not provide a supported consumer API for silently pressing Send from another app, so this build leaves the final Send tap to the user.
