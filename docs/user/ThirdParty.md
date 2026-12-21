# User Handbook - Third party tools and extras

Kuro by itself lacks some functionality - or otherwise requires external files (such as packaging) to operate correctly in a given OS. Addendum to that some external projects provide support files or builds for the emulator.

While most of the links mentioned in this guide are relatively "safe"; we urge users to use their due diligence and appropriately verify the integrity of all files downloaded and ensure they're not compromised.

- [ES-DE Frontend Support](https://github.com/GlazedBelmont/es-de-android-custom-systems)

## Mirrors

The main repository of Kuro is always at <https://github.com/earenbaz80/Kuro>.

Kuro has no official mirrors. Forks and external mirrors may exist on the internet, but we can't guarantee their reliability and/or availability.

If you're someone wanting to make a mirror, fork the repository on GitHub and keep it updated with `main`.

## Configuring Obtainium

Very nice handy app, here's a quick rundown how to configure:

1. Copy the URL: <https://github.com/earenbaz80/Kuro>
2. Open Obtainium and tap `Add App`.
3. Paste the URL into the `App Source URL` field.
4. Obtainium should detect GitHub as the source and read the releases from the repository.
5. Click `Add`: Obtainium should now be able to parse the releases and find the APK files.

## Configuring ES-DE

### Method 1

1. Download the ZIP from [GitHub](https://github.com/GlazedBelmont/es-de-android-custom-systems)
2. Unzip the file and extract `es_systems.xml` and `es_find_rules.xml` to `ES-DE/custom_systems`.
3. Press `Start -> Other Settings -> Alternative Emulators` and set it to Kuro (Standalone).

### Method 2

1. Navigate to `ES-DE/custom_systems`.
2. Add this to your `es_find_rules.xml`:

```xml
<emulator name="KURO">
    <rule type="androidpackage">
        <entry>dev.eden.eden_emulator/org.yuzu.yuzu_emu.activities.EmulationActivity</entry>
    </rule>
</emulator>
```

1. Add this line of text to your `es_systems.xml` underneath where the rest of your switch system entries are:

```xml
<command label="Kuro (Standalone)">%EMULATOR_KURO% %ACTION%=android.nfc.action.TECH_DISCOVERED %DATA%=%ROMPROVIDER%</command>
```

## Configuring GameMode

There is a checkbox to enable gamemode automatically. The `libgamemode.so` library must be findable on the standard `LD_LIBRARY_PATH` otherwise it will not properly be enabled. If for whatever reason it doesn't work, see [Arch wiki: GameMode](https://wiki.archlinux.org/title/GameMode) for more info.

You may launch the emulator directly via the wrapper `gamemode <program>`, and things should work out of the box.
