"""List disclosed Maven runtime licenses from Gradle's cached POMs, including parents."""

import os
from pathlib import Path
from xml.etree import ElementTree

CACHE = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle")) / "caches/modules-2/files-2.1"


def licenses(coordinate, visited=()):
    if coordinate in visited or len(visited) >= 10:
        return "Review required"
    parts = coordinate.split(":")
    if len(parts) != 3 or any("/" in part or ".." in part or not part for part in parts):
        return "Review required"
    poms = list(CACHE.joinpath(*parts).glob("*/*.pom"))
    if len(poms) != 1:
        return "Review required"
    xml = ElementTree.parse(poms[0])
    names = [node.text.strip().replace("|", "/") for node in
             xml.findall("./{*}licenses/{*}license/{*}name") if node.text]
    if names:
        via = " (via " + coordinate + ")" if visited else ""
        return ", ".join(names) + via
    parent = xml.find("./{*}parent")
    if parent is None:
        return "Review required"
    inherited = ":".join(parent.findtext("{*}" + key, "") for key in ("groupId", "artifactId", "version"))
    return licenses(inherited, visited + (coordinate,))


if __name__ == "__main__":
    lock = Path("app/build/audit/gradle.lockfile")
    entries = sorted(line.partition("=")[0] for line in lock.read_text().splitlines() if line)
    print("# Release runtime · اعتماديات التشغيل\n")
    print("Resolved by tools/runtime.init.gradle. POM metadata includes inherited terms and BOMs. "
          "Review notices, bundled binaries and service terms separately. Excludes build and test tools.\n")
    print("تتضمن القائمة بيانات الترخيص المباشرة والموروثة. راجع ملفات الإشعارات وشروط الخدمات قبل التوزيع.\n")
    print("| Maven | License metadata |\n|---|---|")
    for entry in entries:
        print(f"| {entry} | {licenses(entry)} |")
