# InsureTrack – Vehicle insurance tracker

Stores insurance policies for your own and your family's two-wheelers, four-wheelers and other vehicles, and reminds you before they expire.

## Get the APK
1. Create a new **private** repository on GitHub and upload everything in this folder (including the hidden `.github` folder).
2. Open the **Actions** tab → **Build APK**. It runs automatically on upload (or click *Run workflow*). Takes about 5 minutes.
3. Open the finished run → download **InsureTrack-apk** (a zip) → extract `app-debug.apk` and install it on your phone.

## Reminders
- 30 days and 15 days before expiry, then every day from 7 days before until 15 days after expiry.
- Allow notifications when asked. Use ⋮ → *Send test reminder* to confirm they show up.
- On Xiaomi, Redmi, Vivo, Oppo, Realme, OnePlus or Samsung phones, set InsureTrack's battery usage to **Unrestricted / No restrictions** (and allow Autostart), otherwise the phone may block background reminders.
- The **Calendar** button on each policy adds a calendar event a week before expiry as a second safety net.

## Tips
- **Renewed** opens the policy with the expiry moved one year ahead; update the insurer/policy number if they changed, then Save.
- Use ⋮ → *Backup to file* now and then (save it to Google Drive), and *Restore from file* on a new phone.
- The app is signed with a fixed key (`app/insuretrack.jks`), so newer builds install over the old one without losing data. Keep the repo private.
