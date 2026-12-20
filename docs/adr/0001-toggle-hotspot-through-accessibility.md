# Toggle the hotspot through an accessibility service

Android does not let ordinary apps control the hotspot, so an accessibility service opens Quick Settings and taps the hotspot tile. We chose this over Shizuku and device-owner rights because it survives a phone restart and needs no special setup of the phone. The prototype for #2 showed that it works while the phone is locked with the screen off: 12 of 12 attempts passed on a Pixel with Android 17.

## Considered Options

- **Shizuku**: without root, it has to be started by hand again after every phone restart, so the Automation would silently stop working.
- **Device owner**: can only be set up while the phone has no accounts, which is too much for a phone in daily use.

## Consequences

- The tile must be tapped with a gesture (`dispatchGesture`). On the lock screen, the tile ignored `ACTION_CLICK`, most likely because of Android's protection against accidental touches.
- The mechanism depends on the internals of Quick Settings, such as the tile's ID and label, and can break with any Android update. It stays behind `HotspotController`.
- Each toggle turns the screen on and shows Quick Settings for a few seconds.
- Anyone holding the locked phone can use the hotspot tile, because it has to work on the lock screen.
