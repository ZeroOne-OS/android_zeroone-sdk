# zeroone-sdk

The features of ZeroOne OS that are built into Android itself: the framework, the system services,
SystemUI and Settings. They used to sit between the files of Google. Now those files only hold short
calls, and a new Android version has to be merged into much less of our code.

Apps of ZeroOne, like ZeroOne Hub or ZeroEngine, have repositories of their own.

## What is where

| Folder | Compiled into | Group in `Android.bp` |
| --- | --- | --- |
| `framework/java` | `framework.jar` | `zeroone-sdk-framework-sources` |
| `framework/jni` | `libandroid_runtime.so` | `zeroone-sdk-framework-jni-sources` |
| `services/java` | `services.jar` | `zeroone-sdk-services-sources` |
| `services/duckrkp` | AIDL interface of its own | |
| `systemui/src`, `systemui/compose` | SystemUI | `zeroone-sdk-systemui-sources` |
| `wmshell/src` | WindowManager Shell | `zeroone-sdk-wmshell-sources` |
| `settings/src` | Settings | `zeroone-sdk-settings-sources` |
| `overlays` | packages of their own | `zeroone-sdk-overlays` |
| `wallpapers` | `ZeroOneWallpapers`, an app without code | |
| `tools` | not in the ROM | |

The groups are sources, not libraries: each file is compiled together with the part it belongs to
and may use everything in there. The files keep the package of that part.

## Rules

* A new feature gets its own class here. The file of Google gets one call, not the code.
* A new settings key goes to `ZeroOneSystemSettings`, `ZeroOneSecureSettings` or
  `ZeroOneGlobalSettings` in `framework/java/android/provider`. `Settings.System`,
  `Settings.Secure` and `Settings.Global` inherit them.
* A public class or member in `android.*` needs the annotation `@Hide` (`android.annotation.Hide`), it
  is not part of the public API. The build rejects `@hide` in the comment of a new class.
* A class here can only be used in the part of Android that it is compiled into.
* Never switch an old way of Google back on to keep a feature alive. Move the call to the new way.

These stay in `frameworks/base`: AIDL files, resources, tests, code in modules of their own (SettingsLib,
media, pods, compose/core), and small changes that make no sense outside of their method.

## After an update of Android

```
python3 tools/hooks.py check
```

It takes about half a minute, needs no build and lists

* calls that got lost in the merge,
* imports of our files that Android no longer has,
* calls in code that a flag of Google has switched off: the build works, the feature does not,
* files here that nothing uses.

Fix what it finds, then write the new state down with `python3 tools/hooks.py record`. New flag
values come from a phone or a build: `python3 tools/hooks.py flags aconfig_flags.pb ...`, with the
files from `etc/` of `system`, `system_ext`, `product` and `vendor`.

## License

Apache 2.0, if a file does not say something else. See `NOTICE`. The history of the files, with their
authors, came along from the repositories they were in before.
