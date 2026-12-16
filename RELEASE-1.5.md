# ANFLIX Android 1.5.0 RC1

The launcher now opens the bundled Turkish catalogue. The first row links to the existing site experiences. FilmMakinesi uses a Custom Tab with a return action targeting the calling screen. Its browser can choose which controls to show. Use Android Back or Recents if those controls are unavailable.

The on-device shelf keeps up to 60 recent playback entries and stores title metadata for favourites. Recommendations rank candidates by genre overlap with favourites and recent views. There is no cloud recommendation service. Website viewing history stays with the site or browser. Search uses Cinemeta. Voice input is optional and uses the device's speech recognizer, which may process audio online. Platform shortcuts open official destinations and do not grant subscriptions.

## Verify before publishing

1. Run the Android debug workflow on the development branch. Verify the ARM64 and x86_64 builds and their checksums. Debug keys can change between builds.
2. On a phone, check status-bar and keyboard insets. Test all four site shortcuts, both Film return controls, and Android Back from nested dialogs, search and home.
3. Add a title found through search. Restart offline, verify the saved title and clear history independently. Confirm a partially watched Caminandes episode resumes at the right position. Test local videos, rotation, retry, subtitle tracks and the 10-second seek controls.
4. On Android TV, check launcher artwork and D-pad focus in the catalogue and dialogs. Third-party websites and voice recognition depend on device support.
5. Verify voice recognition cancellation, a device without speech recognition, and each official platform shortcut.

The separately packaged AN·1.5 UI preview uses the RC18 AN Reload Android runtime and a separate application ID. It demonstrates the new web interface only. It cannot validate the updated Java code.
