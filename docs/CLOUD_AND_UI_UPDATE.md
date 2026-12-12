# Cloud Backup Fix and UI Redesign

Demo video: [docs/demo/cloud-and-ui-demo.mp4](demo/cloud-and-ui-demo.mp4) (2:25, Pixel 8 Pro emulator)

## Cloud backup now works end to end

The video shows the full flow working: signing in, drawing, saving, backing drawings up to the cloud (cards switch to the cloud check icon and the header counts them as backed up), opening the Cloud Gallery, and sharing. The uploaded images land in `server/uploads/images/<uid>/` on the image server as expected.

### What was broken

Every backup failed with "No internet connection" and nothing ever reached the server. The real error underneath was a `SocketTimeoutException`. There were two causes:

1. **The server could hang forever while checking the sign in token.** Before saving an image, the server downloads Google's public signing keys to verify the Firebase ID token. That download had no timeout, so on networks where Java's IPv6 route to Google stalls, the request never finished and the phone timed out.
2. **The emulator could not reliably reach the server at `10.0.2.2`.** Requests through the emulator's built in network bridge timed out.

### What changed

**Server (`server/`)**
* `ImagesRouting.kt`: the Google key download now has 5 second connect and read timeouts, and a failed token check prints `Token check failed: <reason>` so problems are visible in the terminal.
* `build.gradle.kts`: the server runs with `-Djava.net.preferIPv4Stack=true` to avoid the stalling IPv6 route.
* `Http.kt`: request logging is on, so every call prints a line such as `PUT /images/... -> 201 Created`.
* `gradlew` is now executable.

**App**
* `ImageServerClient.kt`: a 3 second connect timeout, so an unreachable server fails fast instead of hanging the cloud queue.
* `AppNavigation.kt`: cloud error toasts stay on screen longer so they can actually be read.

### Setup for each teammate

1. Put your own `app/google-services.json` in `app/` (it is git ignored).
2. In `local.properties`, add
   ```
   VISION_API_KEY=<your key>
   IMAGE_SERVER_URL=http://localhost:8080
   ```
   The `localhost` URL uses the `adb reverse` tunnel that the build already sets up for every connected device, which works for both the emulator and a USB phone and avoids the `10.0.2.2` problem.
3. Start the image server and leave it running:
   ```
   cd server
   export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # only if Java is not installed
   ./gradlew run
   ```
   Stop it with **Ctrl+C**. Do not use Ctrl+Z: that freezes the server while it still holds port 8080, and every upload then hangs.
4. Click Run in Android Studio.

Note: each image lives on the server of the laptop that uploaded it. A drawing backed up from another teammate's machine only loads while that machine's server is running.

## UI redesign

* **Brand theme**: a custom indigo, violet and coral palette with a matching dark mode, replacing the device's wallpaper based dynamic colors, plus bolder typography and rounder shapes.
* **Living gradient**: the header, splash screen and sign in hero slowly shift between brand colors.
* **Gallery**: a gradient hero header with a greeting and live stats (drawing count and backed up count), cards that cascade in, and a gradient New Drawing button with a springy press and haptic tick.
* **Empty state**: a floating, tilting brush tile with a pulsing glow.
* **Sign in**: a gradient hero with the app mark and a floating form card; the title animates between Sign in and Create account.
* **Canvas**: a gradient AI button, a filled Save button, and a floating pen panel with ringed color swatches.
* **AI analysis**: a spinning sparkle orb with a pulsing halo and bouncing dots while Cloud Vision runs.

All shared motion helpers live in `ui/Effects.kt`.
