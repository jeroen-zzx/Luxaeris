#!/usr/bin/env python3
"""Makes app/src/main/assets/pack.apk: an icon pack with empty places, that the app fills in and signs on the phone.

  pack.py AAPT2 ANDROID.JAR    both from the Android SDK

Only needed when the places or the manifest change. PackMaker.kt relies on the names and numbers here.
"""
import base64, subprocess, sys, tempfile, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLACES, CALENDARS = 800, 3
# A picture of one transparent pixel, only to give each place its name.
EMPTY = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=")
# The app puts the time in place of this number, so that launchers see that the pack has changed.
VERSION = 0x5A17C0DE

MANIFEST = f"""<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="io.github.jeroenzzx.luxaeris.icons"
    android:versionCode="{VERSION}" android:versionName="1">
    <uses-sdk android:minSdkVersion="34" android:targetSdkVersion="36" />
    <application android:allowBackup="false" android:hasCode="false" android:icon="@drawable/pack" android:label="@string/name">
        <!-- No code of its own: an empty screen of Android itself. The filters are those of Luxaeris. -->
        <activity android:name="android.app.Activity" android:exported="true">
            <intent-filter>
                <action android:name="org.adw.launcher.THEMES" />
                <action android:name="org.adw.launcher.icons.ACTION_PICK_ICON" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
            <intent-filter>
                <action android:name="com.novalauncher.THEME" />
                <category android:name="com.novalauncher.category.CUSTOM_ICON_PICKER" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
            <intent-filter>
                <action android:name="com.gau.go.launcherex.theme" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="com.anddoes.launcher.THEME" />
                <category android:name="com.teslacoilsw.launcher.THEME" />
                <category android:name="com.fede.launcher.THEME_ICONPACK" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
        </activity>
    </application>
</manifest>
"""


def main(aapt2, android):
    with tempfile.TemporaryDirectory() as place:
        place = Path(place)
        pictures = place / "res/drawable-nodpi"
        for folder in ("drawable-nodpi", "xml", "values", "values-nl"):
            (place / "res" / folder).mkdir(parents=True)
        names = ["pack", "fold_back"] + [f"fold_{n:03}" for n in range(PLACES)]
        names += [f"fold_day{c}_{d}" for c in range(CALENDARS) for d in range(1, 32)]
        for name in names:
            (pictures / f"{name}.png").write_bytes(EMPTY)
        for name in ("appfilter", "drawable"):
            (place / f"res/xml/{name}.xml").write_text("<resources />")
        for folder, name in (("values", "Luxaeris Colour"), ("values-nl", "Luxaeris Kleur")):
            (place / f"res/{folder}/strings.xml").write_text(f'<resources><string name="name">{name}</string></resources>')
        (place / "AndroidManifest.xml").write_text(MANIFEST)
        subprocess.run([aapt2, "compile", "--no-crunch", "--dir", place / "res", "-o", place / "res.zip"], check=True)
        subprocess.run([aapt2, "link", "-o", place / "linked.apk", "-I", android, "--manifest", place / "AndroidManifest.xml", place / "res.zip"], check=True)
        target = ROOT / "app/src/main/assets/pack.apk"
        # The pictures themselves are left out. The table keeps where they belong.
        with zipfile.ZipFile(place / "linked.apk") as linked, zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as out:
            for name in sorted(linked.namelist()):
                if not name.endswith(".png"):
                    out.writestr(zipfile.ZipInfo(name), linked.read(name), zipfile.ZIP_DEFLATED)
        print(target.stat().st_size, "bytes,", len(names), "places")


if __name__ == "__main__":
    main(*sys.argv[1:3])
