# Security

## Reporting a problem

Please do not post exploit details in a public issue.

1. Use the **Security** tab of this repo and choose **Report a vulnerability** (private).
2. If that button is not there, open a normal issue titled "Security: please contact me" with no details. The maintainer will reply and move the conversation somewhere private.

## How Pocket LM is built

- **No backend.** There are no Pocket LM servers and no accounts. Chats are saved only on your phone, in the app's private storage (not shared storage, and not backed up). You can turn saving off in Settings or delete chats from Chat history.
- **Internet only when you ask.** Downloading models, searching Hugging Face, and the optional web skills. Offline only in Settings blocks all of it.
- **https only.** Cleartext traffic is switched off for the whole app, only Android's own trusted certificates are accepted, and downloads and web requests refuse anything that is not https.
- **Size limits.** Web replies are capped so a huge page cannot crash the app.
- **Safe file names.** Names of imported files are cleaned so a file can never be written outside the models folder.
- **Small footprint.** One permission in use by default (Internet). An optional "All files access" is declared but stays off until you turn it on in Android settings; it only lets Pocket LM use a model file you picked where it sits, instead of copying it. The microphone permission is asked for only if you use voice typing on a phone that has no voice typing screen of its own, and only when you tap Record. No camera, contacts or location permission.
- **No data leaves by backup.** App backup is switched off.
- **Phone actions** (timer, call, maps) only open your phone's own apps, and only after you tap the confirm button.

## Post-quantum cryptography

Pocket LM does not implement its own encryption. Its few web requests use Android's built-in TLS. Post-quantum protection for those connections (the hybrid X25519MLKEM768 key exchange) is negotiated between the phone's TLS stack and the website, so it switches on by itself when both sides support it. Pocket LM needs no code change for that, and nothing here pretends to add it.

## Known limits

- The release APK is currently signed with a **public test key** that is stored in this repo. Replace it with a private key before any wider release.
- Model files are loaded by llama.cpp. Models on Hugging Face are uploaded by anyone, so download only from makers you trust, and keep the app updated.
- Downloaded models are not checked against a published checksum yet.
