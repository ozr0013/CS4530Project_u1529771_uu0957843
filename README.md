# CS 4530 Group Project — Drawing App

## Team Members

| Team Member     | uID      |
|-----------------| -------- |
| Omar Rizwan     | u1529771 |
| Ahmed Ali       | U0957843 |
| Herman Sjaastad | u1670628|

## Project Overview

This repository contains our CS 4530 Group Project: an interactive Drawing App developed according to the provided client requirements.

Our goal is to build the application incrementally, beginning with a functional Phase 1 prototype. This README documents our initial design, planned user interface, task breakdown, implementation responsibilities, testing strategy, and development sequence.

---

# Phase 1 Project Plan

## 1. Prototype Goals

For Phase 1, our goal is to create the core structure of the Drawing App and establish a solid foundation for later phases.

The prototype will focus on:

* Creating the main drawing interface
* Providing a usable drawing canvas
* Implementing the required Phase 1 drawing interactions
* Creating controls for interacting with the canvas
* Establishing navigation and application structure
* Separating UI, drawing logic, and application state
* Adding unit tests for core non-UI functionality

---

# 2. Sketches and Wireframes

## Main Drawing Screen

```text
+----------------------------------------------------------+
|                      DRAWING APP                         |
+----------------------------------------------------------+
|                                                          |
|  Tools                                                   |
|  +--------+                                              |
|  | Select |                                              |
|  | Draw   |          DRAWING CANVAS                      |
|  | Erase  |                                              |
|  +--------+                                              |
|                                                          |
|                                                          |
|                                                          |
|                                                          |
+----------------------------------------------------------+
|  Undo   |   Redo   |   Clear   |   Other Controls       |
+----------------------------------------------------------+
```

The main screen contains the application's drawing canvas and the controls needed to interact with it.

### Navigation Flow

```text
              +-------------------+
              |   Launch Drawing  |
              |       App         |
              +---------+---------+
                        |
                        v
              +-------------------+
              |   Main Drawing    |
              |      Screen       |
              +---------+---------+
                        |
          +-------------+-------------+
          |             |             |
          v             v             v
     Select Tool    Drawing Tool   Other Tools
          |             |             |
          +-------------+-------------+
                        |
                        v
                 Drawing Canvas
```

The application is designed around a primary workspace so users can access drawing functionality without unnecessary navigation between screens.

> Note: These wireframes represent our initial Phase 1 design. The interface may evolve as implementation and usability testing progress.

---

# 3. Planned Application Structure

We plan to separate the application into components responsible for the user interface, drawing behavior, and application state.

### Layouts / UI Components

| Component              | Purpose                                         |
| ---------------------- | ----------------------------------------------- |
| Main Drawing Layout    | Primary application screen                      |
| Drawing Canvas         | Area where users create and manipulate drawings |
| Tool Controls          | Allows the user to select drawing tools         |
| Action Controls        | Provides actions such as undo, redo, or clear   |
| Status / Feedback Area | Displays relevant application feedback          |

### Classes / Components

The exact class names may change as development progresses.

| Class / Component   | Responsibility                                      |
| ------------------- | --------------------------------------------------- |
| `MainActivity`      | Controls the primary application screen             |
| `DrawingView`       | Displays the canvas and handles drawing interaction |
| `DrawingModel`      | Stores drawing data and application state           |
| `DrawingTool`       | Represents the currently selected drawing tool      |
| `DrawingController` | Coordinates user input with drawing behavior        |
| `HistoryManager`    | Manages undo and redo operations                    |

### Important Functions

Potential functions required during Phase 1 include:

```text
handleTouchInput()
startDrawing()
updateDrawing()
finishDrawing()
selectTool()
clearCanvas()
undo()
redo()
renderDrawing()
```

Function names and responsibilities may be adjusted as the implementation develops.

---

# 4. Unit Testing Plan

We will create unit tests alongside the implementation rather than waiting until the end of Phase 1.

Planned tests include:

| Test                    | Purpose                                                      |
| ----------------------- | ------------------------------------------------------------ |
| Drawing model tests     | Verify drawing data is stored correctly                      |
| Tool selection tests    | Verify the active tool changes correctly                     |
| Drawing operation tests | Verify drawing operations modify the model correctly         |
| Clear operation test    | Verify clearing removes drawing data                         |
| Undo test               | Verify the previous operation can be restored                |
| Redo test               | Verify an undone operation can be reapplied                  |
| State tests             | Verify application state remains consistent after operations |

UI-specific behavior will also be manually tested on the target device/emulator.

---

# 5. Task Breakdown

Tasks are listed in their planned implementation order.

| Order | Task                                                  | Assigned To | Deliverable                   |
| ----: | ----------------------------------------------------- |-------------| ----------------------------- |
|     1 | Review client requirements and finalize Phase 1 scope | All Members | Agreed Phase 1 requirements   |
|     2 | Create initial UI wireframes                          | Omar        | UI design and navigation flow |
|     3 | Create main application layout                        | Ahmed       | Main drawing screen           |
|     4 | Implement drawing canvas/view                         | Herman      | Functional canvas             |
|     5 | Create drawing model and state representation         | Omar        | Drawing data model            |
|     6 | Implement user input and drawing behavior             | Herman      | Canvas interaction            |
|     7 | Implement tool controls                               | Ahmed       | Functional tool selection     |
|     8 | Implement drawing actions and state management        | Omar        | Drawing operations            |
|     9 | Write model and state unit tests                      | Omar        | Unit test suite               |
|    10 | Write drawing/tool behavior tests                     | Herman      | Drawing tests                 |
|    11 | Perform UI and integration testing                    | Ahmed       | Verified UI behavior          |
|    12 | Integrate all Phase 1 components                      | All Members | Complete prototype            |
|    13 | Fix bugs and polish the prototype                     | All Members | Stable Phase 1 build          |
|    14 | Review Phase 1 requirements and documentation         | All Members | Final Phase 1 submission      |

---

# 6. Development Sequence

We plan to develop the application in the following sequence:

```text
Requirements
     |
     v
Wireframes
     |
     v
Application Layout
     |
     v
Drawing Model
     |
     v
Drawing Canvas
     |
     v
User Interaction
     |
     v
Tools & Controls
     |
     v
Unit Testing
     |
     v
Integration Testing
     |
     v
Bug Fixes & Polish
     |
     v
Phase 1 Prototype
```

Tasks that do not depend on each other may be developed simultaneously by different team members.

---

# 7. Team Workflow

We will use GitHub to coordinate development.

Each team member will:

* Work on assigned tasks
* Commit changes regularly
* Use descriptive commit messages
* Keep changes focused on the assigned task
* Review integration issues with the team
* Test changes before merging them into the main branch

The team will periodically review progress and adjust the plan if implementation requirements change.

---

# Phase 1 Deliverables

By the end of Phase 1, we expect to have:

* [ ] Main application layout
* [x] Functional drawing canvas
* [x] Core drawing interactions
* [ ] Required tool controls
* [x] Application state/model
* [x] Unit tests for core functionality
* [ ] Integrated Phase 1 prototype
* [ ] Updated project documentation

---

# Phase 4: Cloud Services (Firebase)

Everything is free, with no credit card: **Firebase Authentication** for accounts and **Cloud Firestore** for drawing metadata and shares (both on the free Spark plan), and the **class Ktor server** (from Canvas, extended in `server/`) for the image files, as the instructor offered in place of paid Firebase Storage.

Users sign in with email + password, every save is backed up to the cloud, drawings can be shared with other users by email, and a Cloud Gallery shows **My Cloud**, **Shared by Me** and **Shared with Me**. Any cloud image can be opened in the canvas for viewing or further editing.

## Firebase setup (each teammate, once)

`app/google-services.json` is git-ignored, like the Vision API key in `local.properties`. Without it the app still builds and runs offline, and the sign-in screen says Firebase isn't configured.

1. In the [Firebase console](https://console.firebase.google.com/), open the team project (or create it once and add teammates under *Project settings → Users and permissions*).
2. Add an Android app with package name `com.cs4530.drawingapp`, download `google-services.json`, and put it in `app/`.
3. *Authentication → Sign-in method*: enable **Email/Password**.
4. *Firestore Database*: create a database, then paste `firebase/firestore.rules` into the **Rules** tab and publish.
5. Do **not** enable Firebase Storage or upgrade to Blaze. Images go to the Ktor server instead.

### Google Sign-In (optional)

The sign-in screen also has **Continue with Google** (Credential Manager + Firebase Auth). To turn it on:

1. *Authentication → Sign-in method*: enable **Google** and pick a support email.
2. Get your debug signing key's SHA-1: `./gradlew :app:signingReport` (look under `Variant: debug`). Each teammate's machine has its own debug key.
3. *Project settings → Your apps → Android app*: **Add fingerprint** and paste the SHA-1.
4. Download `google-services.json` again and replace `app/google-services.json`. The new file contains the web client id the app needs; with the old one, the button says Google sign-in isn't set up.

The emulator needs a Google Play system image with a Google account added in Settings. Google users see their display name in the top bar instead of their email; sharing still uses the email.

## Running the image server

```
cd server
./gradlew run
```

It listens on port 8080 (`Responding at http://0.0.0.0:8080`). Leave it running while you use the app. Images are saved in `server/uploads/images/` (git-ignored). The emulator reaches it at `http://10.0.2.2:8080`; for a real phone, put `IMAGE_SERVER_URL=http://<your computer's LAN IP>:8080` in `local.properties` and add that IP to `app/src/main/res/xml/network_security_config.xml`.

The server is the class Ktor server from Canvas with one addition, `server/src/main/kotlin/ImagesRouting.kt`:

| Route | Who | What |
| --- | --- | --- |
| `PUT /images/{uid}/{id}.png` | the signed-in owner | stores the PNG (max 10 MB) |
| `GET /images/{uid}/{id}.png` | anyone with the link | returns the PNG |
| `DELETE /images/{uid}/{id}.png` | the signed-in owner | deletes it |

Writes need `Authorization: Bearer <Firebase ID token>`. The server verifies the token against Google's public keys (issuer and audience = the Firebase project id, set in `application.yaml`) and only allows writes when the token's uid matches `{uid}`. It needs no service account or secret. `ImagesRoutingTest` covers uploads, ownership checks, and path validation.

No composite indexes are needed: every query filters on one field (or equality on two), and lists are sorted on the device.

## Data model

| Where | Path / collection | Fields |
| --- | --- | --- |
| Ktor server | `images/{uid}/{drawingDocId}.png` | the PNG |
| Firestore | `user_drawings/{drawingDocId}` | `userId`, `ownerEmail`, `title`, `imageUrl`, `storagePath`, `timestamp`, `imageVersion`, `sharedWith[]` |
| Firestore | `shared_drawings/{drawingDocId}_{receiverEmail}` | `drawingDocId`, `title`, `imageUrl`, `storagePath`, `senderId`, `senderEmail`, `receiverEmail`, `timestamp`, `imageVersion` |

Emails are stored lowercased. The security rules let a user read and change only their own `user_drawings`; a share can be created, updated or deleted only by its sender (for a drawing they own) and read by its sender or recipient. The image server only accepts writes under the uid in the caller's Firebase ID token.

## Architecture (MVVM)

| Layer | Class | Responsibility |
| --- | --- | --- |
| Repository | `AuthRepository` | Firebase Auth sign up / sign in (email or Google) / sign out; current user as a `Flow` |
| Remote | `GoogleCredentials` | Credential Manager "Sign in with Google" sheet; returns the Google ID token |
| Repository | `CloudRepository` | Image uploads/downloads with progress; Firestore writes (batched); live lists as `Flow`s from snapshot listeners |
| Remote | `ImageServerClient` | OkHttp client for the Ktor server's `/images` routes, with upload progress |
| Repository | `DrawingRepository` | Room + local files; now also saves a PNG preview and the background image, and remembers each drawing's cloud backup (Room v2 migration) |
| ViewModel | `AuthViewModel` | Sign-in form state, validation, error messages |
| ViewModel | `CloudViewModel` | The three lists, offline state, upload/share/unshare/delete/import, progress, toasts |
| UI | `AuthScreen`, `CloudGalleryScreen`, `MainGalleryScreen` | Compose screens |

All Firebase calls are `suspend` functions or `Flow`s (`kotlinx-coroutines-play-services`); nothing blocks the main thread.

## How it behaves

* **Auth**: launch goes to sign in / sign up (email + password, or Google) unless already signed in. The signed-in email is shown in the gallery top bar and account menu; sign out is in that menu. "Continue without an account" keeps local-only use.
* **Backup and sync**: saving a drawing while signed in uploads it automatically (progress bar + toast). Local cards show a cloud-done icon once backed up, or an upload button for older drawings. Signing in on another device lists the same drawings under **My Cloud**.
* **Sharing**: share button on a **My Cloud** card, enter the recipient's email. The recipient sees it under **Shared with Me** in real time. Unshare from **Shared by Me** or from the share dialog; it disappears from the recipient's list. Re-saving a shared drawing updates the image the recipient sees.
* **Feedback and errors**: progress bar with percentage for uploads; toasts for results; offline banner when only cached data is available; a clear message if the image server isn't running; and queued Firestore writes say they'll sync later.

## Manual test checklist

Start the image server first (`cd server`, `./gradlew run`). Use two emulators with two accounts, A and B.

1. Sign up as A, draw, save: toast says it was backed up; it appears under Cloud Gallery → My Cloud.
2. Sign in as A on the second device: the drawing appears under My Cloud; tap it to open it in the canvas.
3. As A, share it with B's email: it shows a "Shared" badge; Shared by Me lists it.
4. As B: Shared with Me lists it with A's email; open it in the canvas and draw on it.
5. As A, unshare: it disappears from B's Shared with Me.
6. Turn on airplane mode and try a backup: you get a "no internet" toast, not a hang or crash.

---

## Repository Information

**Course:** CS 4530
**Project:** Drawing App
**Phase:** Phase 4
**Institution:** University of Utah
