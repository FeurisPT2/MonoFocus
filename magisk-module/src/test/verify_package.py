"""Check that the local Gradle outputs form one consistent MonoFocus release."""
import json
from pathlib import Path
from zipfile import ZipFile

release = Path("app/build/outputs/apk/release")
metadata = json.loads((release / "output-metadata.json").read_text(encoding="utf-8"))
artifact, = metadata["elements"]
apk = release / artifact["outputFile"]
module = Path("magisk-module/build/outputs/MonoFocus-Root-Module.zip")
with ZipFile(apk) as app, ZipFile(module) as archive:
    assert app.testzip() is None and archive.testzip() is None
    assert app.read("assets/xposed_init").strip() == b"com.monofocus.xposed.XposedInit"
    assert archive.read("apk/MonoFocus.apk") == apk.read_bytes(), "Bundled APK differs from release"
    props = dict(line.split("=", 1) for line in archive.read("module.prop").decode().splitlines() if "=" in line)
    assert props["id"] == "monofocus"
    assert props["version"] == "v" + artifact["versionName"]
    assert props["versionCode"] == str(artifact["versionCode"])
    installer = "META-INF/com/google/android/"
    assert archive.read(installer + "updater-script").strip() == b"#MAGISK"
    for name in (
        installer + "update-binary", "action.sh", "service.sh", "post-fs-data.sh",
        "customize.sh", "install_apk.sh", "apply_hosts.sh", "hotinstall.sh", "uninstall.sh",
    ):
        assert archive.getinfo(name).external_attr >> 16 & 0o111 == 0o111, name
        assert b"\r" not in archive.read(name), name
    records = {tuple(line.split()) for line in archive.read("hosts/tiktok.hosts").decode().splitlines() if line}
    ipv4 = {host for addr, host in records if addr == "0.0.0.0"}
    ipv6 = {host for addr, host in records if addr == "::"}
    assert ipv4 == ipv6 and {"tiktok.com", "douyin.com"} <= ipv4

print(f"{apk.name} matches {module.name} ({props['version']}, {len(ipv4)} dual-stack hosts).")
