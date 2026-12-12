# ISAGI — Android Assistant

ISAGI is an open-source Android assistant project. The first milestone focuses on a real Android assistant entry point, a user-initiated default-assistant setup flow, and voice interaction. It is designed to be extended safely with opt-in device integrations.

## Status

**Early development / prototype.** This repository is public, but this first milestone is not a finished Gemini replacement. The app can request Android's assistant role and provides a basic voice conversation screen. Wake-word detection, persistent memory, alarms, messaging, calendar integrations, and robust background operation are not implemented yet.

## Requirements

- Android 10+ (Android 13 recommended for initial testing)
- Android Studio with Android SDK 35
- JDK 17

## Build

Open this repository in Android Studio and build the `app` module, or run the GitHub Actions workflow to produce a debug APK artifact.

## Install and activate

1. Install the APK.
2. Open ISAGI and grant microphone permission only if you want voice input.
3. Tap **Set as default assistant** and confirm Android's system prompt.
4. If Android does not show ISAGI as an option on your device, use Settings → Apps → Default apps → Digital assistant app and check whether ISAGI is listed.

Android controls the assistant-role selection. ISAGI cannot silently replace Gemini or grant itself permissions.

## Privacy and safety

- No hidden recording or covert monitoring.
- No always-on wake-word listener in this prototype.
- Microphone use is initiated by the user through the voice button.
- Future device actions must request the relevant Android permission and clearly explain what they do.
- Confirm before sending messages, making purchases, deleting data, or taking other consequential external actions.
- Never commit API keys, access tokens, signing keys, personal data, or local configuration secrets.

## Roadmap

- [x] Native Android project and public source repository
- [x] Android assistant-role request flow
- [x] User-triggered speech recognition and text-to-speech
- [ ] Assistant session UI polish and device compatibility tests
- [ ] Opt-in wake-word detection with a persistent notification and pause control
- [ ] User-approved alarms, reminders, and calendar integrations
- [ ] Contacts and message drafting with confirmation before sending
- [ ] Local, user-controlled memory and export/delete controls
- [ ] Automated tests and release APKs

## License

MIT. See [LICENSE](LICENSE).
