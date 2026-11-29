# Asesmen SMAKSW (Android)

The app opens the exam page and locks the phone to the app.

- **Mode Ujian** (the default): the phone is pinned to the app, so Home, Recents and app switching don't work.
- **Mode Bebas**: the lock is released, so students can leave the app.

Tap 5 times within 3 seconds:
- **top-right corner** → Mode Bebas
- **top-left corner** → Mode Ujian

## Getting the APK (GitHub builds it)

1. On GitHub, create a new repository. Private is fine.
2. Upload **all** the files in this folder and keep the folders as they are.
   The file `.github/workflows/build.yml` is required. If your computer hides the
   `.github` folder, create it on GitHub instead: **Add file → Create new file**,
   name it `.github/workflows/build.yml`, and paste in its contents.
3. Open the repo's **Actions** tab and wait for **Build APK** to turn green (about 3–5 minutes).
4. Click the run, scroll to **Artifacts**, and download **AsesmenSMAKSW-apk**.
   Unzip it to get `app-debug.apk`.
5. Send the APK to the phone and install it. Android will ask you to allow
   "install unknown apps". Allow it.

## Changing the exam link

Edit `START_URL` in
`app/src/main/java/id/sch/smaksw/ujian/MainActivity.java`, commit the change,
and GitHub will build a new APK.

## Making the lock stronger (recommended)

On each phone: **Settings → Security → App pinning** (the name can differ by brand,
e.g. "Pin windows"). Turn on **"Ask for PIN before unpinning"**.
Without this, a student who knows the unpin gesture can get out.
If they unpin anyway, the app covers the exam with a "Mode Ujian" screen
and counts how many times they left.

## Full lock for school-owned phones (optional)

This removes the "Pin this app?" popup and the unpin gesture completely.
The phone must have **no Google account** added (best done right after a factory reset).
Install the APK, then connect the phone to a computer with USB debugging on and run:

    adb shell dpm set-device-owner id.sch.smaksw.ujian/.AdminReceiver

After that, only the corner taps can unlock the app.
