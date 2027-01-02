#!/usr/bin/env python3
"""
Deterministic JDK 21 compiler, pure-Java unit test runner, PNG avatar verifier,
Dear ImGui 1.92.7.1 shader, Mixin verifier, and MC 1.21.11 bytecode class-reference
checker for liuhui-ai-hud Fabric mod V4.0 (Protocol v1.4).
Resolves local Minecraft 1.21.11 Fabric libraries via MC_DIR environment variable (defaults to ~/.minecraft).
"""
import hashlib
import json
import os
import re
import shutil
import struct
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(r"liuhui_ai_fabric")
SRC_MAIN = ROOT / "src" / "main" / "java"
RES_MAIN = ROOT / "src" / "main" / "resources"
SRC_TEST = ROOT / "src" / "test" / "java"
BUILD_DIR = ROOT / "build"
CLASSES_MAIN = BUILD_DIR / "classes_main"
CLASSES_TEST = BUILD_DIR / "classes_test"
OUT_JAR = BUILD_DIR / "chunkhelm-hud-fabric-1.21.11-5.7.5.jar"

IMGUI_LIBS_DIR = ROOT / "libs_imgui"
IMGUI_BINDING_JAR = IMGUI_LIBS_DIR / "imgui-java-binding-1.92.7.1.jar"
IMGUI_LWJGL3_JAR = IMGUI_LIBS_DIR / "imgui-java-lwjgl3-1.92.7.1.jar"
IMGUI_NATIVES_JAR = IMGUI_LIBS_DIR / "imgui-java-natives-windows-1.92.7.1.jar"
MC_DIR = Path(os.environ.get("MC_DIR", str(Path.home() / ".minecraft")))
FABRIC_PROFILE_DIR = Path(os.environ.get("MC_FABRIC_PROFILE_DIR", str(MC_DIR / "versions" / "1.21.11-Fabric 0.20.1")))
LIBS_DIR = MC_DIR / "libraries"
LWJGL_OPENGL_JAR = LIBS_DIR / "org" / "lwjgl" / "lwjgl-opengl" / "3.3.3" / "lwjgl-opengl-3.3.3.jar"
SPONGE_MIXIN_JAR = LIBS_DIR / "net" / "fabricmc" / "sponge-mixin" / "0.17.5+mixin.0.8.7" / "sponge-mixin-0.17.5+mixin.0.8.7.jar"

MC_CLIENT_JAR = FABRIC_PROFILE_DIR / ".fabric" / "remappedJars" / "minecraft-1.21.11-0.20.1" / "client-intermediary.jar"
FABRIC_LOADER_JAR = LIBS_DIR / "net" / "fabricmc" / "fabric-loader" / "0.20.1" / "fabric-loader-0.20.1.jar"
PROCESSED_MODS_DIR = FABRIC_PROFILE_DIR / ".fabric" / "processedMods"
TARGET_JRE21_JAVA = Path(r"jdk21\jdk-21.0.13.1+2-jre\bin\java.exe")

JDK_BIN = Path(r"C:\Program Files\Java\jdk-25.0.5.0.3\bin")
if not (JDK_BIN / "javac.exe").exists():
    JDK_BIN = Path(r"C:\Program Files\Java\jdk-27.0.1.0.3\bin")
JAVAC = str(JDK_BIN / "javac.exe")
JAVA = str(TARGET_JRE21_JAVA) if TARGET_JRE21_JAVA.exists() else str(JDK_BIN / "java.exe")

EXPECTED_AVATARS = [
    "default", "architect", "redstone_engineer", "lore_keeper", "railfan", "tourguide",
]

FORBIDDEN_CLEANROOM_TOKENS = [
    tok.strip() for tok in os.environ.get("CLEANROOM_FORBIDDEN_TOKENS", "").split(",") if tok.strip()
]

EXPECTED_UI_CHROME = [
    ("card_212121_r10", 24, 24),
    ("composer_r14", 32, 32),
    ("popover_r12", 28, 28),
    ("pill_hover_r6", 16, 16),
    ("pill_subtle_r6", 16, 16),
    ("pill_blue_r8", 20, 20),
    ("pill_track_r8", 20, 20),
    ("send_btn_blue", 48, 48),
    ("send_btn_blue_hover", 48, 48),
    ("send_btn_disabled", 48, 48),
    ("slider_thumb", 48, 48),
    ("unread_badge_blue", 32, 32),
    ("brand_mark", 48, 48),
]


def collect_cp() -> list[Path]:
    cp: list[Path] = [MC_CLIENT_JAR, FABRIC_LOADER_JAR]
    seen = {MC_CLIENT_JAR.resolve(), FABRIC_LOADER_JAR.resolve()}
    for p in sorted(PROCESSED_MODS_DIR.glob("fabric-*.jar")):
        rp = p.resolve()
        if rp not in seen:
            seen.add(rp)
            cp.append(p)
    for manifest in [
        MC_DIR / "versions" / "1.21.11" / "1.21.11.json",
        FABRIC_PROFILE_DIR / "1.21.11-Fabric 0.20.1.json",
    ]:
        if not manifest.exists():
            continue
        data = json.loads(manifest.read_text(encoding="utf-8"))
        for lib in data.get("libraries", []):
            art = lib.get("downloads", {}).get("artifact")
            rel = art.get("path") if art else None
            if not rel and "name" in lib:
                parts = lib["name"].split(":")
                if len(parts) >= 3:
                    rel = f"{parts[0].replace('.', '/')}/{parts[1]}/{parts[2]}/{parts[1]}-{parts[2]}.jar"
            if not rel:
                continue
            jp = LIBS_DIR / rel
            if jp.exists() and "natives" not in jp.name.lower():
                rp = jp.resolve()
                if rp not in seen:
                    seen.add(rp)
                    cp.append(jp)
    for extra in [IMGUI_BINDING_JAR, IMGUI_LWJGL3_JAR, LWJGL_OPENGL_JAR, SPONGE_MIXIN_JAR]:
        if not extra.exists():
            raise FileNotFoundError(f"Required V4.0 ImGui/Mixin compile JAR missing: {extra}")
        rp = extra.resolve()
        if rp not in seen:
            seen.add(rp)
            cp.append(extra)
    return cp


def extract_referenced_classes(data: bytes) -> set[str]:
    pos = 8
    cp_count = struct.unpack_from(">H", data, pos)[0]
    pos += 2
    cp = [None] * cp_count
    i = 1
    while i < cp_count:
        tag = data[pos]
        pos += 1
        if tag == 1:
            ln = struct.unpack_from(">H", data, pos)[0]
            pos += 2
            cp[i] = ("Utf8", data[pos:pos + ln].decode("utf-8", errors="replace"))
            pos += ln
        elif tag in (3, 4):
            pos += 4
        elif tag in (5, 6):
            pos += 8
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            idx = struct.unpack_from(">H", data, pos)[0]
            pos += 2
            if tag == 7:
                cp[i] = ("Class", idx)
        elif tag in (9, 10, 11, 12, 17, 18):
            pos += 4
        elif tag == 15:
            pos += 3
        i += 1
    refs = set()
    for item in cp:
        if item and item[0] == "Class":
            t = cp[item[1]]
            if t and t[0] == "Utf8" and t[1].startswith("net/minecraft/"):
                refs.add(t[1] + ".class")
    return refs


def should_skip_shaded_entry(entry_name: str) -> bool:
    upper = entry_name.upper()
    if entry_name.endswith("/"):
        return True
    if upper == "META-INF/MANIFEST.MF":
        return True
    if upper.startswith("META-INF/LICENSE") or upper.startswith("META-INF/NOTICE"):
        return True
    if upper.startswith("META-INF/") and (
        upper.endswith(".SF") or upper.endswith(".DSA") or upper.endswith(".RSA") or upper.endswith(".EC")
    ):
        return True
    if upper.startswith("META-INF/INDEX.LIST"):
        return True
    return False


def promote_jar_atomically(staged_jar: Path, target_jar: Path, expected_sha256: str, expected_size: int, simulate_corrupt: bool = False) -> None:
    target_jar.parent.mkdir(parents=True, exist_ok=True)
    backup_jar = target_jar.parent / f".{target_jar.name}.bak_{os.getpid()}"
    if backup_jar.exists():
        backup_jar.unlink()
    had_prev = target_jar.exists()
    backed_up = False
    replaced = False
    try:
        if had_prev:
            shutil.copy2(target_jar, backup_jar)
            backed_up = True
        os.replace(staged_jar, target_jar)
        replaced = True
        if simulate_corrupt:
            target_jar.write_bytes(b"\xDE\xAD\xBE\xEF")
        actual_bytes = target_jar.read_bytes()
        actual_sha = hashlib.sha256(actual_bytes).hexdigest()
        if len(actual_bytes) != expected_size or actual_sha != expected_sha256:
            raise RuntimeError(
                f"HUD POST-SWAP SHA256 MISMATCH: expected {expected_sha256}/{expected_size}, got {actual_sha}/{len(actual_bytes)}"
            )
    except Exception:
        if backed_up and backup_jar.exists():
            os.replace(backup_jar, target_jar)
        elif replaced and target_jar.exists():
            try:
                target_jar.unlink()
            except OSError:
                pass
        raise
    # Non-fatal cleanup of backup OUTSIDE rollback try/except!
    if backed_up and backup_jar.exists():
        try:
            backup_jar.unlink()
        except OSError as exc:
            print(f"  [WARN] Non-fatal: failed removing HUD backup {backup_jar}: {exc}")


def run_hud_rollback_self_test() -> None:
    import tempfile
    with tempfile.TemporaryDirectory(prefix="chunkhelm_hud_rb_") as td:
        root = Path(td)
        target = root / "chunkhelm-hud-test.jar"
        staged = root / "chunkhelm-hud-test.jar.tmp"
        prev_bytes = b"VERIFIED_PREVIOUS_HUD_JAR_V574"
        new_bytes = b"NEW_STAGED_HUD_JAR_V575"
        target.write_bytes(prev_bytes)
        prev_sha = hashlib.sha256(prev_bytes).hexdigest()
        staged.write_bytes(new_bytes)
        new_sha = hashlib.sha256(new_bytes).hexdigest()
        threw = False
        try:
            promote_jar_atomically(staged, target, new_sha, len(new_bytes), simulate_corrupt=True)
        except RuntimeError:
            threw = True
        if not threw:
            raise RuntimeError("HUD_ROLLBACK_SELF_TEST FAILED: simulated corruption did not throw!")
        restored = target.read_bytes()
        restored_sha = hashlib.sha256(restored).hexdigest()
        if restored != prev_bytes or restored_sha != prev_sha:
            raise RuntimeError(f"HUD_ROLLBACK_SELF_TEST FAILED: restored SHA256 {restored_sha} != {prev_sha}")
        print(f"  HUD_ROLLBACK_SELF_TEST_PASS: simulated post-swap corruption aborted & restored previous HUD JAR untouched (SHA256={restored_sha})")


def main() -> None:
    if CLASSES_MAIN.exists():
        shutil.rmtree(CLASSES_MAIN)
    if CLASSES_TEST.exists():
        shutil.rmtree(CLASSES_TEST)
    CLASSES_MAIN.mkdir(parents=True, exist_ok=True)
    CLASSES_TEST.mkdir(parents=True, exist_ok=True)

    # [0/6] V5.7.5 R2 HARD FULL-CJK/FULLWIDTH ZERO-SOURCE GATE BEFORE javac!
    print("[0/6] Running HARD Full-CJK/Fullwidth Zero-Source Gate on src/main/java...")
    cjk_re = re.compile(r"[\u3400-\u4DBF\u4E00-\u9FFF\uF900-\uFAFF\u3000-\u303F\uFF00-\uFFEF]")
    cjk_source_violations = []
    for java_src in sorted(SRC_MAIN.rglob("*.java")):
        src_lines = java_src.read_text(encoding="utf-8").splitlines()
        for lno, raw_ln in enumerate(src_lines, 1):
            if cjk_re.search(raw_ln):
                cjk_source_violations.append(f"{java_src.name}:{lno}: {raw_ln.strip()[:100]}")
    if cjk_source_violations:
        raise RuntimeError(f"V5.7.5 ZERO-CJK SOURCE GATE FAILED ({len(cjk_source_violations)} lines): {cjk_source_violations[:10]}")
    print("  V575_ZERO_CJK_JAVA_SOURCE_GATE_PASS: 0 full-CJK/fullwidth chars across all Fabric HUD src/main/java/**/*.java")

    # Guard against Dear ImGui 1.92 C++ IM_ASSERT crash traps
    for jf in SRC_MAIN.rglob("*.java"):
        src = jf.read_text(encoding="utf-8")
        if re.search(r"ImGui\.input(?:Int|Float|Double|Scalar)\s*\([^;]*EnterReturnsTrue", src):
            raise RuntimeError(f"ImGui IM_ASSERT guard: {jf.name} passes EnterReturnsTrue to InputInt/Float/Double/Scalar!")
        if re.search(r"ImGui\.beginChild\s*\([^;]*ImGuiWindowFlags\.AlwaysAutoResize", src):
            raise RuntimeError(f"ImGui IM_ASSERT guard: {jf.name} passes ImGuiWindowFlags.AlwaysAutoResize to beginChild() (use ImGuiChildFlags.AutoResizeY)!")
        if "scaleAllSizes(" in src and "setSeparatorSize(Math.max(1.0f" not in src:
            raise RuntimeError(f"ImGui IM_ASSERT guard: {jf.name} calls scaleAllSizes() without clamping setSeparatorSize >= 1.0f!")
        if re.search(r"ImGui\.(?:text|textColored|textDisabled|textWrapped|setTooltip|bulletText|labelText)\s*\(", src):
            raise RuntimeError(f"ImGui printf-crash guard: {jf.name} calls raw printf-taking ImGui.text*/setTooltip()! Use AiImGuiStudio.*Safe() / ImGui.textUnformatted()!")
        if re.search(r"\.set(?:Ini|Log)Filename\s*\(", src):
            raise RuntimeError(f"ImGui multi-context heap-corruption guard: {jf.name} calls setIniFilename/setLogFilename() (free()s .rdata literal across contexts in imgui-java 1.92.7.1)!")

    cp = collect_cp()
    cp_str = ";".join(str(p) for p in cp)
    srcs = sorted(str(p) for p in SRC_MAIN.rglob("*.java"))
    print(f"[1/6] Compiling {len(srcs)} Fabric 1.21.11 V5.0 client sources (with Dear ImGui 1.92.7.1 + Mixin)...")
    proc = subprocess.run(
        [JAVAC, "--release", "21", "-encoding", "UTF-8", "-cp", cp_str, "-d", str(CLASSES_MAIN), *srcs],
        capture_output=True, text=True, encoding="utf-8", errors="replace"
    )
    if proc.returncode != 0:
        print(proc.stdout)
        print(proc.stderr)
        sys.exit(proc.returncode)

    print("[2/6] Verifying class major versions <= 65 & MC 1.21.11 intermediary class refs...")
    with zipfile.ZipFile(MC_CLIENT_JAR) as mcz:
        mc_classes = set(mcz.namelist())
    max_major = 0
    cnt = 0
    missing_refs = set()
    for cf in CLASSES_MAIN.rglob("*.class"):
        b = cf.read_bytes()
        major = (b[6] << 8) | b[7]
        max_major = max(max_major, major)
        if major > 65:
            raise RuntimeError(f"{cf.name} has major {major} > 65")
        for ref in extract_referenced_classes(b):
            if ref not in mc_classes:
                missing_refs.add((cf.name, ref))
        cnt += 1
    if missing_refs:
        raise RuntimeError(f"Missing MC 1.21.11 classes: {missing_refs}")
    print(f"  Verified {cnt} mod classes (max major = {max_major}, 0 missing MC class refs).")

    staging_dir = BUILD_DIR / f".staging_{os.getpid()}"
    if staging_dir.exists():
        shutil.rmtree(staging_dir)
    staging_dir.mkdir(parents=True, exist_ok=True)
    staged_jar = staging_dir / f"{OUT_JAR.name}.tmp"

    try:
        print(f"[3/6] Packaging staged HUD JAR {staged_jar} (shading imgui-java 1.92.7.1 + Windows native DLL)...")
        written_entries: set[str] = set()
        shaded_count = 0
        with zipfile.ZipFile(staged_jar, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            for f in sorted(CLASSES_MAIN.rglob("*.class")):
                rel = f.relative_to(CLASSES_MAIN).as_posix()
                zf.write(f, rel)
                written_entries.add(rel)
            for f in sorted(RES_MAIN.rglob("*")):
                if f.is_file():
                    rel = f.relative_to(RES_MAIN).as_posix()
                    zf.write(f, rel)
                    written_entries.add(rel)
            for shade_jar in [IMGUI_BINDING_JAR, IMGUI_LWJGL3_JAR, IMGUI_NATIVES_JAR]:
                if not shade_jar.exists():
                    raise FileNotFoundError(f"Missing ImGui shade JAR: {shade_jar}")
                with zipfile.ZipFile(shade_jar, "r") as szf:
                    for info in szf.infolist():
                        name = info.filename
                        if should_skip_shaded_entry(name) or name in written_entries:
                            continue
                        zf.writestr(name, szf.read(name))
                        written_entries.add(name)
                        shaded_count += 1

        print("[4/6] Verifying fabric.mod.json, first-party MIT LICENSE.txt, mixin, imgui-java64.dll, cleanroom gate, and 19/19 PNGs inside staged JAR...")
        with zipfile.ZipFile(staged_jar) as zf:
            names = set(zf.namelist())
            meta = json.loads(zf.read("fabric.mod.json").decode("utf-8"))
            assert meta["id"] == "liuhui_ai_hud"
            assert meta["name"] == "ChunkHelm HUD", f"Expected name ChunkHelm HUD, got {meta.get('name')}"
            assert meta["version"] == "5.7.5", f"Expected version 5.7.5, got {meta.get('version')}"
            assert meta.get("license") == "MIT", f"Expected fabric.mod.json license == 'MIT', got {meta.get('license')}"
            assert meta.get("mixins") == ["liuhui_ai_hud.mixins.json"], f"Unexpected mixins: {meta.get('mixins')}"
            assert "liuhui_ai_hud.mixins.json" in names, "Missing liuhui_ai_hud.mixins.json in JAR"
            assert "META-INF/LICENSE.txt" in names, "Missing first-party META-INF/LICENSE.txt in HUD JAR!"
            assert "META-INF/LICENSE" not in names, "Shaded dependency META-INF/LICENSE leaked into root JAR!"
            first_party_lic = zf.read("META-INF/LICENSE.txt").decode("utf-8")
            assert len(first_party_lic) >= 1000, f"META-INF/LICENSE.txt too short ({len(first_party_lic)} < 1000)"
            assert "LiuhuiStudio" in first_party_lic and "MIT License" in first_party_lic, "META-INF/LICENSE.txt missing LiuhuiStudio MIT header!"
            print(f"  HUD_LICENSE_GATE_PASS: META-INF/LICENSE.txt ({len(first_party_lic)} bytes, MIT / LiuhuiStudio, 0 shaded META-INF/LICENSE hijack)")
            for lic in [
                "META-INF/licenses/DEAR_IMGUI_MIT_LICENSE.txt",
                "META-INF/licenses/IMGUI_JAVA_MIT_LICENSE.txt",
                "META-INF/licenses/MOJANG_DISCLAIMER.txt",
            ]:
                assert lic in names, f"Missing bundled compliance license inside JAR: {lic}"
            mojang_txt = zf.read("META-INF/licenses/MOJANG_DISCLAIMER.txt").decode("utf-8")
            assert "NOT AN OFFICIAL MINECRAFT PRODUCT" in mojang_txt, "Missing Mojang statutory disclaimer!"
            mix_cfg = json.loads(zf.read("liuhui_ai_hud.mixins.json").decode("utf-8"))
            assert mix_cfg.get("client") == ["GameRendererAiImGuiMixin"], f"Unexpected client mixins: {mix_cfg.get('client')}"
            assert mix_cfg.get("injectors", {}).get("defaultRequire") == 0, "Mixin defaultRequire must be 0!"
            assert "net/liuhui/ai/hud/mixin/GameRendererAiImGuiMixin.class" in names, "Missing mixin class!"
            dll_entry = "io/imgui/java/native-bin/imgui-java64.dll"
            assert dll_entry in names, f"Missing {dll_entry} in JAR!"
            dll_size = zf.getinfo(dll_entry).file_size
            assert dll_size > 1_000_000, f"Unexpectedly small imgui-java64.dll: {dll_size}"
            assert "imgui/ImGui.class" in names, "Missing shaded imgui/ImGui.class!"
            assert "imgui/gl3/ImGuiImplGl3.class" in names, "Missing shaded imgui/gl3/ImGuiImplGl3.class!"

            # Cleanroom scan over all mod classes & mod resources
            clean_violations = []
            for entry_name in names:
                for tok in FORBIDDEN_CLEANROOM_TOKENS:
                    if tok.lower() in entry_name.lower():
                        clean_violations.append(f"PATH:{tok} in {entry_name}")
                if entry_name.startswith("net/liuhui/") and entry_name.endswith(".class"):
                    cdata = zf.read(entry_name)
                    pos = 8
                    cp_cnt = struct.unpack_from(">H", cdata, pos)[0]
                    pos += 2
                    idx = 1
                    while idx < cp_cnt and pos < len(cdata):
                        tag = cdata[pos]
                        pos += 1
                        if tag == 1:
                            ln = struct.unpack_from(">H", cdata, pos)[0]
                            pos += 2
                            sval = cdata[pos:pos + ln].decode("utf-8", errors="replace")
                            pos += ln
                            for tok in FORBIDDEN_CLEANROOM_TOKENS:
                                if tok.lower() in sval.lower():
                                    clean_violations.append(f"CP:{tok} in {entry_name}: {sval[:60]}")
                        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
                            pos += 4
                        elif tag in (5, 6):
                            pos += 8
                            idx += 1
                        elif tag in (7, 8, 16, 19, 20):
                            pos += 2
                        elif tag == 15:
                            pos += 3
                        else:
                            break
                        idx += 1
                elif entry_name.endswith((".json", ".txt", ".md", ".yml", ".properties")):
                    txt = zf.read(entry_name).decode("utf-8", errors="replace")
                    for tok in FORBIDDEN_CLEANROOM_TOKENS:
                        if tok.lower() in txt.lower():
                            clean_violations.append(f"RES:{tok} in {entry_name}")
            if clean_violations:
                raise RuntimeError(f"Fabric HUD CLEANROOM GATE FAILED: {clean_violations[:10]}")
            print(f"  CLEANROOM_GATE_PASS: {OUT_JAR.name} (0 forbidden hits across mod classes & resources)")

            for pid in EXPECTED_AVATARS:
                path = f"assets/liuhui_ai_hud/textures/personas/{pid}.png"
                if path not in names:
                    raise RuntimeError(f"Missing avatar PNG in JAR: {path}")
                data = zf.read(path)
                if data[:8] != b"\x89PNG\r\n\x1a\n":
                    raise RuntimeError(f"Invalid PNG header: {path}")
                w, h = struct.unpack_from(">II", data, 16)
                if (w, h) != (64, 64):
                    raise RuntimeError(f"Avatar {path} expected 64x64, got {w}x{h}")
            for cname, ew, eh in EXPECTED_UI_CHROME:
                path = f"assets/liuhui_ai_hud/textures/ui/{cname}.png"
                if path not in names:
                    raise RuntimeError(f"Missing UI chrome PNG in JAR: {path}")
                data = zf.read(path)
                if data[:8] != b"\x89PNG\r\n\x1a\n":
                    raise RuntimeError(f"Invalid PNG header: {path}")
                w, h = struct.unpack_from(">II", data, 16)
                if (w, h) != (ew, eh):
                    raise RuntimeError(f"UI chrome {path} expected {ew}x{eh}, got {w}x{h}")

        print("[5/6] Compiling & running pure-Java unit tests on Temurin JRE 21...")
        test_cp = f"{CLASSES_MAIN};{RES_MAIN};{IMGUI_BINDING_JAR};{IMGUI_LWJGL3_JAR};{IMGUI_NATIVES_JAR};{LWJGL_OPENGL_JAR}"
        tsrcs = sorted(str(p) for p in SRC_TEST.rglob("*.java"))
        tproc = subprocess.run(
            [JAVAC, "--release", "21", "-encoding", "UTF-8", "-cp", test_cp, "-d", str(CLASSES_TEST), *tsrcs],
            capture_output=True, text=True, encoding="utf-8", errors="replace"
        )
        if tproc.returncode != 0:
            print(tproc.stdout)
            print(tproc.stderr)
            sys.exit(tproc.returncode)
        rproc = subprocess.run(
            [JAVA, "-cp", f"{CLASSES_TEST};{CLASSES_MAIN};{RES_MAIN}", "net.liuhui.ai.hud.HarnessHudStateTest"],
            capture_output=True, text=True, encoding="utf-8", errors="replace"
        )
        print(rproc.stdout.strip())
        if rproc.returncode != 0:
            print(rproc.stderr)
            sys.exit(rproc.returncode)

        print("[6/6] Running REAL native JNI Dear ImGui 1.92.7.1 verification gate...")
        jni_cp = f"{CLASSES_TEST};{CLASSES_MAIN};{RES_MAIN};{IMGUI_BINDING_JAR};{IMGUI_LWJGL3_JAR};{IMGUI_NATIVES_JAR}"
        jproc = subprocess.run(
            [JAVA, "-cp", jni_cp, "net.liuhui.ai.hud.imgui.ImGuiNativeProbeTest"],
            capture_output=True, text=True, encoding="utf-8", errors="replace"
        )
        print(jproc.stdout.strip().encode("ascii", errors="replace").decode("ascii") if sys.stdout.encoding and sys.stdout.encoding.lower() != "utf-8" else jproc.stdout.strip())
        if jproc.returncode != 0:
            print(jproc.stderr)
            sys.exit(jproc.returncode)

        # Isolated rollback self-test + atomic promotion ONLY AFTER ALL gates pass!
        run_hud_rollback_self_test()
        staged_bytes = staged_jar.read_bytes()
        staged_sha256 = hashlib.sha256(staged_bytes).hexdigest()
        promote_jar_atomically(staged_jar, OUT_JAR, staged_sha256, len(staged_bytes))
        print(f"  HUD_POST_SWAP_SHA256_OK: {OUT_JAR} ({len(staged_bytes)} bytes) SHA256={staged_sha256}")
        print(f"  OK: {OUT_JAR}")
        print(f"  SIZE_BYTES = {len(staged_bytes)}")
        print(f"  SHA256     = {staged_sha256}")
        print(f"  SHADED     = {shaded_count} ImGui entries (dll={dll_size} B)")
        print(f"  ASSETS     = {len(EXPECTED_AVATARS)}/{len(EXPECTED_AVATARS)} avatars + {len(EXPECTED_UI_CHROME)}/{len(EXPECTED_UI_CHROME)} UI chrome PNGs ({len(EXPECTED_AVATARS)+len(EXPECTED_UI_CHROME)}/{len(EXPECTED_AVATARS)+len(EXPECTED_UI_CHROME)})")
        print(f"  MIXIN      = liuhui_ai_hud.mixins.json (client=['GameRendererAiImGuiMixin'], defaultRequire=0)")
        print("BUILD_AND_VERIFY_V5_OK")
    finally:
        if staging_dir.exists():
            shutil.rmtree(staging_dir, ignore_errors=True)


if __name__ == "__main__":
    main()
