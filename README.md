# Farkle

The Farkle dice game for Android, for several players, with shake-to-roll.

## What it does

- A setup screen adds players, and a settings screen changes the options.
- On each turn you roll six dice, either with a button or by shaking the phone (the accelerometer, through `SensorEventListener`). You select the scoring dice, then either roll the rest again or bank the points. A roll with no scoring dice is a Farkle, and you lose the turn's points.
- `FarkleViewModel` holds the players, the current turn score and the dice. `FarkleGame.kt` has the scoring rules.

```mermaid
stateDiagram-v2
  [*] --> Roll
  Roll --> Farkle: no scoring dice
  Roll --> Select: scoring dice
  Select --> Roll: roll remaining
  Select --> Bank: bank score
  Farkle --> NextPlayer
  Bank --> NextPlayer
  NextPlayer --> Roll
```

## Requirements

- Android Studio (or the Gradle wrapper with a JDK 17+)
- minSdk 24, targetSdk 36

Built with Kotlin and Jetpack Compose. Application ID: `com.example.farkle`.

## Build and run

```sh
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew installDebug         # install on a connected device
```

Or open the folder in Android Studio and press Run.

## Project layout

```
app/src/main/
java/com/example/farkle/FarkleGame.kt
java/com/example/farkle/FarkleViewModel.kt
java/com/example/farkle/MainActivity.kt
```

## Licence

Private, all rights reserved.
