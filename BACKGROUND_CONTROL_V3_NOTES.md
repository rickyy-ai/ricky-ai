# Rickyy Voice Assistant - Background Control V3

## Fixes in this build

- Background-recognized text is logged with tag `RickyyVoiceService`.
- Local phone-control commands are executed before AI fallback.
- Commands that look like phone-control commands are never sent to the AI server when parsing fails.
- Supports wake word and command in the same sentence, for example: `Hey Baby open YouTube`.
- More Telugu-English command variants for app opening, calling, SMS and WhatsApp.
- Outgoing contact calls use `TelecomManager.placeCall()` instead of relying on an Activity launch.
- Speech recognizer is recreated after a recognition-service disconnect on supported Android versions.
- Background app launch still requires the user-granted `Display over other apps` permission on Android 10+.

## Test commands

- Hey Baby -> Open YouTube
- Hey Baby open YouTube
- YouTube ni open cheyyi
- Open chey Telegram
- Rakesh ki call cheyyi
- Call Rakesh
- Rakesh ki SMS send cheai I am coming
- Rakesh ki I am coming ani SMS send cheai
- Rakesh ki WhatsApp lo I am coming ani send cheai
- Cut call
- Close app

## Logcat filter

Use:

`RickyyVoiceService|AppActionManager|ActivityTaskManager|RickyyAI`

Expected useful logs include:

- `Recognized: "open youtube"`
- `Executing LOCAL device command: open youtube`
- `LOCAL command result=true command="open youtube"`

If app launch still does not appear, check for:

- `Display over other apps permission is OFF`
- `Background activity launch blocked!` from ActivityTaskManager

## AI backend

The project still contains the existing backend URL in `AiApiClient.java`:

`http://10.224.33.85:3000/`

If your PC/server IP changed, update this URL. This only affects AI/backend questions; V3 device-control commands should not need the AI backend.
