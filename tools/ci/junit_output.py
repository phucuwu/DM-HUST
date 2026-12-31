"""Bundle Maven suites for GitHub job outputs without logs or JVM properties."""

import base64
import gzip
from pathlib import Path
from xml.etree import ElementTree as ET


def bundle(directory):
    suites = ET.Element("testsuites")
    for path in sorted(directory.rglob("TEST-*.xml")):
        suite = ET.parse(path).getroot()
        for parent in suite.iter():
            for child in list(parent):
                if child.tag in {"properties", "system-out", "system-err"}:
                    parent.remove(child)
        suites.append(suite)
    if suites.find(".//testcase") is None:
        raise ValueError(f"No JUnit cases in {directory}")
    encoded = base64.b64encode(gzip.compress(ET.tostring(suites, encoding="utf-8")))
    # Each output becomes one environment variable on the Linux runner.
    if len(encoded) > 120_000:
        raise ValueError(f"JUnit output too large for one environment variable in {directory}")
    return encoded.decode("ascii")


if __name__ == "__main__":
    for runner in ("surefire", "failsafe"):
        print(f"{runner}={bundle(Path('target') / (runner + '-reports'))}")
