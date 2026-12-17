# JACpot Student Marketplace

## Our Goal!

Our application's goal is to be a dedicated, user-friendly online marketplace designed specifically for John Abbott College. Its purpose is to create a welcoming space where students can easily connect to buy, sell, and request academic materials and everyday essentials from their peers.
The majority of this app is complete and functional, but as an end product we still consider it in progress. This was made as a team project throughout the course of App Dev 2 at John Abbott College.

## Quick-start

To test/use our app, we are currently hosted on web at https://jacpot.canner.app! The backend may take 1-2 minutes to start up, and the app is made for John Abbott students.
Build and run JACpot from this repository. The Gradle wrapper is included, so you do not install Gradle yourself. The first build downloads Gradle 9.5.1.

### Desktop

From the repo root:

```bat
gradlew.bat :desktopApp:run
```

This compiles the project and opens the desktop window. To build a Windows installer instead of launching the app:

```bat
gradlew.bat :desktopApp:packageMsi
```

The installer is written under `desktopApp/build/compose/binaries/main/msi/`.

### Android

From the repo root, with a device or emulator connected:

```bat
gradlew.bat :androidApp:installDebug
```

To build the APK without installing it:

```bat
gradlew.bat :androidApp:assembleDebug
```

The APK is `androidApp/build/outputs/apk/debug/androidApp-debug.apk`. The application id is `com.example.multiplatformapplication`.

### Web

Optionally, you can use the web link https://jacpot.canner.app (may take 1-2 minutes to launch backend), or from the repo root:

```bat
gradlew.bat :webApp:wasmJsBrowserDevelopmentRun
```

Gradle starts a local dev server and opens the app in a browser. Leave that process running while you use the site.

## Screenshots of application

All screenshots are from the Android app. The web version uses the same screens, laid out for wider windows.

<table>
  <tr>
    <th>Login</th>
    <th>Marketplace</th>
    <th>Create a listing</th>
  </tr>
  <tr>
    <td><img src="./attachments/LoginScreen.png" alt="The screen where students log in" width="250"></td>
    <td><img src="./attachments/MarketplaceListingScreen.png" alt="The marketplace screen showing listings" width="250"></td>
    <td><img src="./attachments/CreateListingScreen.png" alt="The screen to create a listing to sell" width="250"></td>
  </tr>
  <tr>
    <td>Students sign in with their JAC account.</td>
    <td>Browse, search and filter listings from other students.</td>
    <td>Add photos, a price and details for an item to sell.</td>
  </tr>
  <tr>
    <th>Chats</th>
    <th>Chat</th>
    <th>Profile</th>
  </tr>
  <tr>
    <td><img src="./attachments/BrowseChatScreen.png" alt="The list of the student's chats" width="250"></td>
    <td><img src="./attachments/ChatScreen.png" alt="A chat between a buyer and a seller" width="250"></td>
    <td><img src="./attachments/ProfileScreen.png" alt="The student's profile screen" width="250"></td>
  </tr>
  <tr>
    <td>See every chat for items you're buying or selling.</td>
    <td>Agree on a price and meetup spot with the other student.</td>
    <td>Edit your profile and photo, and manage your listings and requests.</td>
  </tr>
</table>

### Made with

Kotlin, Compose Multiplatform, Ktor, PostgresSQL and Docker.

## Team members

- Jaden Mayoff ([MayoffJaden@gmail.com](mailto:MayoffJaden@gmail.com))
- Christopher Cardoza ([cardozachristopher1@gmail.com](mailto:cardozachristopher1@gmail.com))
- Luca Maiolo ([lucamaiolo07@gmail.com](mailto:lucamaiolo07@gmail.com))
