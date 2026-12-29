"""Verify Salt Artist host contracts by reading ZIP/class bytes, never loading classes.

Example (replace both paths with your local installation paths):
  python scripts/verify-host.py --jar "/path/to/SPW/app/ffmpeg-x64.dll" \
      --java-home "/path/to/jdk-25" --output build/reports/host-compatibility/1.21.0

The classpath archive is named ffmpeg-x64.dll in Steam's SPW distribution.
Only the output directory is written. Exit code 1 means a contract was not verified.
The output contains local host class files and disassembly; keep it out of source control.
"""
import argparse
import hashlib
import json
import re
import shutil
import struct
import subprocess
import sys
import zipfile
from pathlib import Path

NAVIGATION = "com/xuncorp/voxzen/ui/navigation/ComposableSingletons$AppNavigation_desktopKt"
ARTIST_ROUTE = "com/xuncorp/voxzen/ui/navigation/ScreenRoute$ArtistContent"
ALBUM_ROUTE = "com/xuncorp/voxzen/ui/navigation/ScreenRoute$AlbumContent"
PAGE_DESCRIPTOR = re.compile(r"\(L" + re.escape(ARTIST_ROUTE) + r";L(androidx/compose/ui/[^;]+);Landroidx/compose/runtime/Composer;II\)V\Z")


def parse_class(blob):
    if blob[:4] != b"\xca\xfe\xba\xbe":
        raise ValueError("Invalid class magic")
    count = struct.unpack_from(">H", blob, 8)[0]
    cp = [None] * count
    position, index = 10, 1
    while index < count:
        tag = blob[position]
        position += 1
        if tag == 1:
            size = struct.unpack_from(">H", blob, position)[0]
            position += 2
            cp[index] = (tag, blob[position:position + size].decode("utf-8", "replace"))
            position += size
        elif tag in (3, 4, 5, 6):
            position += 8 if tag in (5, 6) else 4
            if tag in (5, 6):
                index += 1
        elif tag in (7, 8, 16, 19, 20):
            cp[index] = (tag, struct.unpack_from(">H", blob, position)[0])
            position += 2
        elif tag in (9, 10, 11, 12, 17, 18):
            cp[index] = (tag, *struct.unpack_from(">HH", blob, position))
            position += 4
        elif tag == 15:
            position += 3
        else:
            raise ValueError(f"Unknown constant-pool tag {tag}")
        index += 1
    refs = []
    for index, value in enumerate(cp):
        if value and value[0] in (10, 11):
            nt = cp[value[2]]
            refs.append({"cpIndex": index, "owner": cp[cp[value[1]][1]][1],
                         "name": cp[nt[1]][1], "descriptor": cp[nt[2]][1]})
    access, this_class, _ = struct.unpack_from(">HHH", blob, position)
    position += 6
    interface_count = struct.unpack_from(">H", blob, position)[0]
    position += 2
    interfaces = []
    for _ in range(interface_count):
        interface_index = struct.unpack_from(">H", blob, position)[0]
        position += 2
        interfaces.append(cp[cp[interface_index][1]][1])
    members = []
    for kind in ("field", "method"):
        count = struct.unpack_from(">H", blob, position)[0]
        position += 2
        for _ in range(count):
            flags, name_index, descriptor_index, attributes = struct.unpack_from(">HHHH", blob, position)
            position += 8
            members.append({"kind": kind, "access": flags, "name": cp[name_index][1],
                            "descriptor": cp[descriptor_index][1]})
            for _ in range(attributes):
                _, size = struct.unpack_from(">HI", blob, position)
                position += 6 + size
    return {"name": cp[cp[this_class][1]][1], "access": access, "interfaces": interfaces,
            "members": members, "refs": refs}


def codepoints(name):
    return [f"U+{ord(char):04X}" for char in name.rsplit("/", 1)[-1] if ord(char) > 127]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, required=True,
                        help="Local SPW classpath archive (ffmpeg-x64.dll); no archive is bundled")
    parser.add_argument("--java-home", type=Path, help="JDK installation containing bin/javap")
    parser.add_argument("--javap", type=Path, help="Explicit javap executable (otherwise use the JDK or PATH)")
    parser.add_argument("--output", type=Path, default=Path("build/reports/host-compatibility/current"))
    args = parser.parse_args()
    javap_name = "javap.exe" if sys.platform == "win32" else "javap"
    javap = args.javap or (args.java_home / "bin" / javap_name if args.java_home else shutil.which("javap"))
    if not javap or not Path(javap).is_file():
        parser.error("Supply --java-home or --javap, or put javap on PATH")
    jar_path = args.jar.resolve(strict=True)
    out = args.output.resolve()
    out.mkdir(parents=True, exist_ok=True)
    report = {"archive": str(jar_path), "archiveBytes": jar_path.stat().st_size,
              "archiveSha256": hashlib.sha256(jar_path.read_bytes()).hexdigest(),
              "classes": {}, "checks": [], "errors": []}
    config_path = jar_path.parent / "Salt Player for Windows.cfg"
    if config_path.exists():
        version = re.search(r"-Djpackage\.app-version=([^\r\n]+)", config_path.read_text(encoding="utf-8"))
        report["hostVersion"] = version.group(1) if version else None
        report["configSha256"] = hashlib.sha256(config_path.read_bytes()).hexdigest()
    profile = (report.get("hostVersion") or "").partition("-")[0]
    modern = profile in ("1.20.0", "1.21.0")
    wrapped = profile == "1.21.0"
    ui = "androidx/compose/ui/"
    salt_ui = "com/moriafly/salt/ui/"
    composer = "Landroidx/compose/runtime/Composer;"
    artist_entity = "com/xuncorp/voxzen/data/entity/Artist"
    artist_row = "com/xuncorp/voxzen/data/\u052b" if wrapped else artist_entity
    avatar_descriptor = f"(L{artist_row};Landroidx/compose/ui/Modifier;{composer}II)V"
    if modern:
        page_id, vm_id, avatar_id, item_id, scaffold_id, repo_id = {
            "1.20.0": ("\u021d", "\u1027", "\u025f", "\u03a3", "\u062b", "\u068d"),
            "1.21.0": ("\u0b24", "\u0f00", "\u054c", "\u0844", "\u05e6", "\u06c7"),
        }[profile]
    local_descriptor = "Landroidx/compose/runtime/ProvidableCompositionLocal;"

    def check(name, passed, details=None):
        report["checks"].append({"name": name, "passed": bool(passed), "details": details})
        if not passed:
            report["errors"].append(name)

    with zipfile.ZipFile(jar_path) as archive:
        cached = {}

        def read(name):
            if name not in cached:
                cached[name] = parse_class(archive.read(name + ".class"))
            return cached[name]

        def dump(label, name):
            blob = archive.read(name + ".class")
            class_path = out / (label + ".class")
            class_path.write_bytes(blob)
            # ASCII filename avoids Windows javap's Unicode argv code-page trap.
            result = subprocess.run([str(javap), "-J-Dfile.encoding=UTF-8", "-J-Dsun.stdout.encoding=UTF-8",
                                     "-p", "-c", "-s", "-classpath", str(jar_path), str(class_path)],
                                    stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
            (out / (label + ".javap.txt")).write_bytes(result.stdout)
            check("javap:" + label, result.returncode == 0)
            report["classes"][label] = {"name": name, "codepoints": codepoints(name),
                                        "sha256": hashlib.sha256(blob).hexdigest()}
            return result.stdout.decode("utf-8", "replace")

        def member_exists(name, member_name, descriptor, flags):
            return any(m["name"] == member_name and m["descriptor"] == descriptor and
                       m["access"] & flags == flags for m in read(name)["members"])

        nav = read(NAVIGATION)
        page_refs = [r for r in nav["refs"] if PAGE_DESCRIPTOR.fullmatch(r["descriptor"])]
        report["artistPageCandidates"] = page_refs
        check("unique artist page reference in navigation", len(page_refs) == 1, page_refs)
        navigation_dump = dump("navigation-callsite", NAVIGATION)
        if len(page_refs) == 1:
            page = page_refs[0]
            view_model = PAGE_DESCRIPTOR.fullmatch(page["descriptor"]).group(1)
            if modern:
                check(f"{profile} artist page mapping", (page["owner"], page["name"], view_model) ==
                      (ui + page_id, "\u037f", ui + vm_id))
            check("artist page public static method", member_exists(page["owner"], page["name"], page["descriptor"], 0x0001 | 0x0008))
            count = len(re.findall(r"^\s+\d+: invokestatic\s+#" + str(page["cpIndex"]) + r"\s", navigation_dump, re.MULTILINE))
            check("one artist page invocation in navigation", count == 1, count)
            report["artistPage"] = {**page, "invocationsInNavigation": count, "methodCodepoints": codepoints(page["name"]), "viewModel": view_model}
            page_dump = dump("artist-page", page["owner"])
            dump("artist-view-model", view_model)
            avatars = [r for r in read(page["owner"])["refs"] if r["descriptor"] == avatar_descriptor]
            report["avatarCandidates"] = avatars
            check("unique artist avatar reference in page", len(avatars) == 1, avatars)
            if len(avatars) == 1:
                avatar = avatars[0]
                if modern:
                    check(f"{profile} artist avatar mapping", (avatar["owner"], avatar["name"]) ==
                          (ui + avatar_id, "\u037f"))
                check("avatar public static method", member_exists(avatar["owner"], avatar["name"], avatar["descriptor"], 0x0001 | 0x0008))
                count = len(re.findall(r"^\s+\d+: invokestatic\s+#" + str(avatar["cpIndex"]) + r"\s", page_dump, re.MULTILINE))
                check("one avatar invocation in artist page", count == 1, count)
                report["avatar"] = {**avatar, "invocationsInPage": count, "methodCodepoints": codepoints(avatar["name"])}
                dump("artist-avatar", avatar["owner"])
                callers = []
                avatar_bytes = avatar_descriptor.encode("utf-8")
                for entry in archive.namelist():
                    if not entry.endswith(".class"):
                        continue
                    blob = archive.read(entry)
                    if avatar_bytes not in blob:
                        continue
                    data = parse_class(blob)
                    for ref in data["refs"]:
                        if all(ref[key] == avatar[key] for key in ("owner", "name", "descriptor")):
                            callers.append({"caller": data["name"], **ref})
                report["avatarCallers"] = callers
                item_callers = [r for r in callers if r["caller"] not in (page["owner"], avatar["owner"])]
                check("one external avatar item caller", len(item_callers) == 1, item_callers)
                if len(item_callers) == 1:
                    item = item_callers[0]
                    if modern:
                        check(f"{profile} directory item mapping", item["caller"] == ui + item_id)
                    item_dump = dump("artist-item", item["caller"])
                    count = len(re.findall(r"^\s+\d+: invokestatic\s+#" + str(item["cpIndex"]) + r"\s", item_dump, re.MULTILINE))
                    check("one avatar invocation in artist item", count == 1, count)

        directory_profiles = {
            "1.19.1": ("\u0417", "\u05e1", "\u04db$\u0528", "\u09aa"),
            "1.19.2": ("\u0417", "\u05e1", "\u04db$\u0528", "\u09aa"),
            "1.19.3": ("\u0998", "\u05e6", "\u0c36$\u0528", "\u06cb"),
            "1.20.0": ("\u0116", "\u10b6", "\u0258$\u0528", "\u0455"),
            "1.21.0": ("\u022f", "\u01aa", "\u0725$\u0528", "\u0e99"),
        }
        if profile in directory_profiles:
            directory, vm, ready, group = (ui + n for n in directory_profiles[profile])
            page_descriptor = "(L" + vm + ";Landroidx/compose/runtime/Composer;II)V"
            directory_hook_dump = dump("directory-screen-020", directory)
            for label, name in (("directory-ready-020", ready), ("directory-group-020", group)):
                dump(label, name)
                fields = [m for m in read(name)["members"] if m["kind"] == "field" and not m["access"] & 8 and m["descriptor"] == "Ljava/util/List;"]
                check(label + " owns exactly one List field", len(fields) == 1)
            check("directory public screen signature", member_exists(directory, "\u037f", page_descriptor, 1 | 8))
            check("directory exact StateFlow getter signature", member_exists(vm, "\u052a", "()Lkotlinx/coroutines/flow/StateFlow;", 1))
            directory_refs = [r for r in nav["refs"] if r["owner"] == directory and r["name"] == "\u037f" and r["descriptor"] == page_descriptor]
            check("directory unique navigation reference", len(directory_refs) == 1)
            if len(directory_refs) == 1:
                count = len(re.findall(r"^\s+\d+: invokestatic\s+#" + str(directory_refs[0]["cpIndex"]) + r"\s", navigation_dump, re.MULTILINE))
                check("directory one navigation UI invocation", count == 1, count)
            if modern:
                group_signature = ("Ljava/util/List<L" + group + "<").encode("utf-8")
                check("directory ready list contains the mapped group",
                      group_signature in archive.read(ready + ".class"))
                if wrapped:
                    dump("directory-artist-row", artist_row)
                    check("directory artist wrapper getter", member_exists(artist_row, "\u037f", f"()L{artist_entity};", 1))
                    check("directory ready groups contain wrapped artists",
                          f"Ljava/util/List<L{group}<Ljava/lang/Object;L{artist_row};>;>;".encode() in archive.read(ready + ".class"))
                    check("directory artist entity properties", all(member_exists(artist_entity, name, descriptor, 1)
                          for name, descriptor in (("getName", "()Ljava/lang/String;"), ("getCover", "()Ljava/lang/String;"),
                                                   ("isFavorite", "()Z"))))
                grid_descriptor = ("(Landroidx/compose/foundation/lazy/grid/GridCells;Landroidx/compose/ui/Modifier;"
                                   "Landroidx/compose/foundation/lazy/grid/LazyGridState;Landroidx/compose/foundation/layout/PaddingValues;Z"
                                   "Landroidx/compose/foundation/layout/Arrangement$Vertical;Landroidx/compose/foundation/layout/Arrangement$Horizontal;"
                                   "Landroidx/compose/foundation/gestures/FlingBehavior;ZLandroidx/compose/foundation/OverscrollEffect;"
                                   "Landroidx/compose/foundation/lazy/layout/LazyLayoutCacheWindow;Lkotlin/jvm/functions/Function1;"
                                   + composer + "III)V")
                grid_type = "androidx/compose/foundation/lazy/grid/LazyGridDslKt"
                grid_refs = [ref for ref in read(directory)["refs"] if ref["owner"] == grid_type and
                             ref["name"] == "LazyVerticalGrid" and ref["descriptor"] == grid_descriptor]
                check("directory grid overload with cache window", len(grid_refs) == 1, grid_refs)
                if len(grid_refs) == 1:
                    count = len(re.findall(r"^\s+\d+: invokestatic\s+#" + str(grid_refs[0]["cpIndex"]) + r"\s",
                                           directory_hook_dump, re.MULTILINE))
                    check("directory grid unique invocation", count == 1, count)
                    check("directory grid overload public static", member_exists(grid_type, "LazyVerticalGrid", grid_descriptor, 9))

        # Verify additive background/batch interfaces alongside the original directory contracts.
        # Discover from source markers/signatures instead of duplicating HookTargets.
        directory_screens = []
        for entry in archive.namelist():
            if entry.endswith(".class") and b"com.xuncorp.voxzen.ui.screen.artist.ArtistScreen (ArtistScreen.kt:" in archive.read(entry):
                directory_screens.append(entry[:-6])
        check("one native artist directory screen", len(directory_screens) == 1, directory_screens)
        if len(directory_screens) == 1:
            directory_name = directory_screens[0]
            directory = read(directory_name)
            dump("directory-screen", directory_name)
            scaffold_pattern = re.compile(r"\(Landroidx/compose/ui/Modifier;Lkotlin/jvm/functions/Function2;Ljava/lang/String;Ljava/lang/String;"
                                          r"Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function4;L([^;]+);"
                                          r"Lkotlin/jvm/functions/Function4;Landroidx/compose/runtime/Composer;II\)V\Z")
            scaffolds = [ref for ref in directory["refs"] if scaffold_pattern.fullmatch(ref["descriptor"])]
            check("one directory BasicScreenBox callback contract", len(scaffolds) == 1, scaffolds)
            if len(scaffolds) == 1:
                scaffold = scaffolds[0]
                options = scaffold_pattern.fullmatch(scaffold["descriptor"]).group(1)
                dump("directory-scaffold", scaffold["owner"])
                report["directoryAppearance"] = {"screen": directory_name, "scaffold": scaffold, "options": options}
                if modern:
                    check(f"{profile} directory scaffold mapping", (scaffold["owner"], scaffold["name"], options) ==
                          (ui + scaffold_id, "\u037f", salt_ui + "screen/BasicScreenStyle"))
            check("directory calls native LazyVerticalGrid", any(ref["owner"] == "androidx/compose/foundation/lazy/grid/LazyGridDslKt"
                                                                  and ref["name"] == "LazyVerticalGrid" for ref in directory["refs"]))
            vm_candidates = [member for member in directory["members"] if member["access"] & 9 == 9 and
                             re.fullmatch(r"\(Landroidx/compose/ui/[^;]+;Landroidx/compose/runtime/Composer;II\)V", member["descriptor"])]
            check("one directory view model contract", len(vm_candidates) == 1, vm_candidates)
            if len(vm_candidates) == 1:
                vm_name = vm_candidates[0]["descriptor"].split(';')[0][2:]
                dump("directory-view-model", vm_name)
                vm_getters = [member for member in read(vm_name)["members"] if member["kind"] == "method" and
                              member["access"] & 1 == 1 and member["descriptor"] == "()Lkotlinx/coroutines/flow/StateFlow;"]
                check("one directory view model StateFlow getter", len(vm_getters) == 1 and vm_getters[0]["name"] == "\u052a", vm_getters)
                nav_refs = [ref for ref in nav["refs"] if ref["owner"] == directory_name and
                            ref["descriptor"] == f"(L{vm_name};Landroidx/compose/runtime/Composer;II)V"]
                check("one directory navigation callsite reference", len(nav_refs) == 1, nav_refs)
                repos = [ref for ref in read(vm_name)["refs"] if ref["owner"].startswith("androidx/compose/ui/") and
                         ref["descriptor"] == "()Lkotlinx/coroutines/flow/Flow;"]
                check("one unfiltered artist repository flow", len(repos) == 1, repos)
                if len(repos) == 1:
                    repo = repos[0]
                    dump("directory-artist-repository", repo["owner"])
                    report["directoryArtistRepository"] = repo
                    if modern:
                        companion = repo["owner"] + "$\u037f"
                        check(f"{profile} artist repository mapping", (repo["owner"], repo["name"]) ==
                              (ui + repo_id, "\u0528"))
                        if wrapped:
                            check("artist repository flow contains wrapped artists",
                                  f"Flow<Ljava/util/List<L{artist_row};>;>;".encode() in archive.read(repo["owner"] + ".class"))
                        check("artist repository companion field", member_exists(repo["owner"], "\u037f", "L" + companion + ";", 9))
                        check("artist repository companion accessor", member_exists(companion, "\u037f", "()L" + repo["owner"] + ";", 9))

        contracts = [
            ("playback-controller", "com/xuncorp/voxzen/service/PlaybackController", [
                ("INSTANCE", "Lcom/xuncorp/voxzen/service/PlaybackController;", 0x0001 | 0x0008),
                ("setPlaybackQueue", "(Ljava/util/List;I)V", 0x0001),
                ("setPlaybackQueue", "(Lcom/xuncorp/pisces/PiscesMediaItem;)V", 0x0001)]),
            ("pisces-media-item", "com/xuncorp/pisces/PiscesMediaItem", [
                ("<init>", "(" + "Ljava/lang/String;" * 6 + ")V", 0x0001)]),
            ("app-navigation", "com/xuncorp/voxzen/ui/navigation/AppNavigationKt", [
                ("getLocalNavigator", "()Landroidx/compose/runtime/ProvidableCompositionLocal;", 0x0001 | 0x0008)]),
            ("navigator", "com/xuncorp/voxzen/ui/navigation/Navigator", [
                ("back", "()V", 0x0001),
                ("navigate", "(Lcom/xuncorp/voxzen/ui/navigation/ScreenRoute;)V", 0x0001)]),
            ("artist-route", ARTIST_ROUTE, [("<init>", "(Ljava/lang/String;)V", 0x0001),
                                           ("getName", "()Ljava/lang/String;", 0x0001)]),
            ("album-route", ALBUM_ROUTE, [("<init>", "(Ljava/lang/String;Ljava/lang/String;)V", 0x0001)]),
        ]
        if len(directory_screens) == 1 and not modern:
            contracts += [
                ("directory-theme-locals", ui + "\u02b6", [(name, "()" + local_descriptor, 9) for name in ("\u037f", "\u0528")]),
                ("directory-theme-configs", ui + "\u02e4", [("\u037f", "(L" + ui + "\u02e4;Z)L" + ui + "\u02e4;", 9),
                                                            ("\u037f", "()Z", 1)]),
                ("directory-theme-colors", ui + "\u02b4", [(name, "()L" + ui + "\u0374;", 1) for name in ("\u037f", "\u0528")]),
                ("directory-theme-palette", ui + "\u0374", [("\u052a", "()J", 1)]),
            ]
        if modern:
            playback = "com/xuncorp/voxzen/service/PlaybackController"
            check("playback prepare/play queue actions", all(member_exists(playback, name, "()V", 1) for name in ("prepare", "play")))
            workshop_library = ui + ("\u0a8c" if wrapped else "\u0240")
            dump("workshop-library", workshop_library)
            check("raw track query on Workshop library implementation",
                  "com/xuncorp/spw/workshop/api/WorkshopApi$Library" in read(workshop_library)["interfaces"])
            accessor_descriptor = f"(L{workshop_library};)Lkotlin/jvm/functions/Function1;"
            accessors = [member for member in read(workshop_library)["members"] if member["kind"] == "method" and
                         member["access"] & 9 == 9 and member["descriptor"] == accessor_descriptor]
            check("unique raw library query accessor", len(accessors) == 1, accessors)
            check("raw library query returns native track list",
                  b"Continuation<-Ljava/util/List<Lcom/xuncorp/voxzen/data/entity/Track;" in archive.read(workshop_library + ".class"))
            check("raw track added time getter", member_exists("com/xuncorp/voxzen/data/entity/Track", "getAddedTime", "()J", 1))
        if modern or profile == "1.19.3":
            app_config = "com/xuncorp/voxzen/util/AppConfig"
            window_style = "com/xuncorp/voxzen/ui/theme/SpwWindowStyle"
            check("host window style singleton", member_exists(app_config, "INSTANCE", "L" + app_config + ";", 9))
            check("host window style getter", member_exists(app_config, "getSpwWindowStyle", "()L" + window_style + ";", 1))
            style_bytes = archive.read(window_style + ".class")
            check("host window style names", all(name.encode("utf-8") in style_bytes for name in
                ("None", "WindowsAcrylic", "WindowsMica", "WindowsMicaAlt")))
            navigator = "com/xuncorp/voxzen/ui/navigation/Navigator"
            artist_route = "com/xuncorp/voxzen/ui/navigation/ScreenRoute$Artist"
            check("navigation back stack getter", member_exists(navigator, "getNavBackStack",
                  "()Landroidx/navigation3/runtime/NavBackStack;", 1))
            check("artist directory route singleton", member_exists(artist_route, "INSTANCE", "L" + artist_route + ";", 9))
            nav_scope = "androidx/navigation3/ui/LocalNavAnimatedContentScopeKt"
            check("navigation animated scope local", member_exists(nav_scope, "getLocalNavAnimatedContentScope",
                  "()Landroidx/compose/runtime/ProvidableCompositionLocal;", 9))
            check("navigation exit alpha label", b"Built-in" in archive.read("androidx/compose/animation/AnimatedVisibilityKt.class") and
                  b" alpha" in archive.read("androidx/compose/animation/EnterExitTransitionKt.class"))
            nav_tint, nav_preserve, nav_surface, main_surface_name = {
                "1.19.3": ("\u06ba", "\u018e", "\u092c", "\u0525"),
                "1.20.0": ("\u067a", "\u09ac", "\u07dc", "\u044f"),
                "1.21.0": ("\u06b7", "\u0207", "\u0431", "\u09a4"),
            }[profile]
            nav_tint, nav_preserve, nav_surface = (ui + n for n in (nav_tint, nav_preserve, nav_surface))
            check("navigation tint getter", member_exists(nav_tint, "\u037f", "(" + composer + ")J", 9) and
                  b"navigationContentBackgroundColor" in archive.read(nav_tint + ".class"))
            check("navigation tint preserve getter", member_exists(nav_preserve, "\u037f", "(" + composer + ")Z", 9) and
                  b"preserveMiniPlayerNavigationBackground" in archive.read(nav_preserve + ".class"))
            check("navigation surface uses host tint", any(ref["owner"] == nav_tint and ref["name"] == "\u037f" and
                  ref["descriptor"] == "(" + composer + ")J" for ref in read(nav_surface)["refs"]))
            main_surface = read(ui + main_surface_name)
            check("preserved navigation background uses host tint", any(ref["owner"] == nav_tint and
                  ref["name"] == "\u037f" and ref["descriptor"] == "(FFZLandroidx/compose/ui/Modifier;" + composer + "II)V"
                  for ref in main_surface["refs"]) and any(ref["owner"] == nav_preserve and ref["name"] == "\u037f" and
                  ref["descriptor"] == "(" + composer + ")Z" for ref in main_surface["refs"]))
            if modern:
                song_types = {
                    "1.20.0": ("\u0919", "\u057b", "\u0455", "\u09a2", "\u0281", "\u0759", "\u0681", "\u0d2d", "\u017b", "\u0aa4"),
                    "1.21.0": ("\u0a28", "\u0236", "\u0e99", "\u10b9", "\u0c8f", "\u03a3", "\u03db", "\u0168", "\u10bf", "\u01e9"),
                }[profile]
                (native_list, native_menu, native_group, group_key, list_state, list_state_arg,
                 row_options, header_options, menu_options, wallpaper_glass) = (ui + n for n in song_types)
                popup_state = salt_ui + "popup/PopupState"
                popup_anchor = salt_ui + "popup/PopupMenuAnchor"
                popup_members = [("getExpend", "()Z", 1), ("expend", "()V", 1), ("dismiss", "()V", 1)]
                menu_anchor_param = "L" + popup_anchor + ";"
                theme_locals = salt_ui + "SaltThemeKt"
                theme_types = [salt_ui + n for n in ("SaltConfigs", "SaltDynamicColors", "SaltTextStyles", "SaltDimens",
                                                     "SaltShapes", "SaltMaterial", "screen/BasicScreenStyle")]
                theme_accessors = ["access$getLocal" + n.rsplit("/", 1)[-1] + "$p" for n in theme_types]
                config_descriptor = "L" + theme_types[0] + ";"
                contracts += [
                    ("directory-theme-configs", theme_types[0], [("isDarkTheme", "()Z", 1),
                     ("getIndication", "()Landroidx/compose/foundation/Indication;", 1),
                     ("copy", "(ZLandroidx/compose/foundation/Indication;)" + config_descriptor, 1)]),
                    ("directory-theme-colors", theme_types[1], [(n, "()L" + salt_ui + "SaltColors;", 1) for n in ("getLight", "getDark")]),
                    ("directory-theme-palette", salt_ui + "SaltColors", [("getBackground-0d7_KjU", "()J", 1)]),
                    ("host-text-style", salt_ui + "ContentStyleKt", [("getLocalTextStyle", "()" + local_descriptor, 9)]),
                    ("song-popup-anchor", popup_anchor, [("<init>", "()V", 1), ("open", "(Lkotlin/jvm/functions/Function0;)V", 1)]),
                    ("song-popup-anchor-modifier", popup_anchor + "Kt", [("popupMenuAnchor",
                     "(Landroidx/compose/ui/Modifier;" + menu_anchor_param + ")Landroidx/compose/ui/Modifier;", 9)]),
                    ("song-glass-effect", salt_ui + "material/GlassKt", [("getLocalGlassEffect", "()" + local_descriptor, 9)]),
                    ("song-wallpaper-glass", wallpaper_glass, [("\u037f", "()" + local_descriptor, 9)]),
                ]
            else:
                native_list, native_menu, native_group, group_key = (ui + n for n in ("\u05ea", "\u0e09", "\u06cb", "\u03d3"))
                list_state, list_state_arg, row_options, header_options, menu_options = (
                    ui + n for n in ("\u049b", "\u019b", "\u0936", "\u071a", "\u066f")
                )
                popup_state, menu_anchor_param = ui + "\u05dc", ""
                popup_members = [("\u037f", "()Z", 1), ("\u0528", "()V", 1), ("\u0529", "()V", 1)]
                theme_locals = ui + "\u02b6"
                theme_types = [ui + n for n in ("\u02e4", "\u02b4", "\u02b2", "\u02e1", "\u02ee", "\u07f4", "\u093d")]
                theme_accessors = ["\u037f", "\u0528", "\u0529", "\u052a", "\u052b", "\u052c", "\u052d"]
            menu_descriptor = f"(L{popup_state};Ljava/util/Set;L{menu_options};{menu_anchor_param}{composer}II)V"
            list_descriptor = (f"(Ljava/util/List;Landroidx/compose/ui/Modifier;L{list_state};ZZZL{row_options};"
                               f"Lkotlin/jvm/functions/Function2;L{header_options};L{menu_options};"
                               f"Landroidx/compose/foundation/layout/PaddingValues;{composer}III)V")
            check("song list source marker", b"com.xuncorp.voxzen.ui.screen.track.TrackLazyColumn (TrackLazyColumn.kt:" in
                  archive.read(native_list + ".class"))
            check("song menu source marker", b"com.xuncorp.voxzen.ui.screen.track.popupmenu.MultipleTrackPopupMenu (MultipleTrackPopupMenu.kt:" in
                  archive.read(native_menu + ".class"))
            check("song list references native menu", any(ref["owner"] == native_menu and ref["name"] == "\u037f" and
                  ref["descriptor"] == menu_descriptor for ref in read(native_list)["refs"]))
            if wrapped:
                # Artist rows changed in 1.21.0. The song bridges still require unwrapped Track objects.
                track = "Lcom/xuncorp/voxzen/data/entity/Track;"
                check("song groups still contain native tracks",
                      f"(Ljava/util/List<L{native_group}<L{group_key};{track}>;>;Landroidx/compose/ui/Modifier;L{list_state};".encode()
                      in archive.read(native_list + ".class"))
                check("song menu still receives native tracks",
                      f"(L{popup_state};Ljava/util/Set<{track}>;L{menu_options};".encode() in archive.read(native_menu + ".class"))
            no_group = group_key + "$\u0528"
            check("song no-group key implements track group key", group_key in read(no_group)["interfaces"])
            for name in theme_types:
                check("song theme value class " + name, read(name)["name"] == name)
            report["songNative"] = {"profile": profile, "list": native_list, "menu": native_menu,
                                    "themeValueTypes": theme_types,
                                    "scope": "Class bytes and ABI only; live CompositionLocals and menu actions require runtime verification"}
            contracts += [
                ("song-native-list", native_list, [("\u037f", list_descriptor, 9)]),
                ("song-native-group", native_group, [("<init>", "(Ljava/lang/Object;Ljava/util/List;)V", 1)]),
                ("song-native-no-group", no_group, [("\u037f", "L" + no_group + ";", 9)]),
                ("song-native-list-state", list_state, [("<init>", "(L" + list_state_arg + ";)V", 1)]),
                ("song-native-menu", native_menu, [("\u037f", menu_descriptor, 9)]),
                ("song-native-menu-state", popup_state, [("<init>", "(Z)V", 1), *popup_members]),
                ("song-native-track", "com/xuncorp/voxzen/data/entity/Track",
                 [(name, "()Ljava/lang/String;", 1) for name in ["getId", "getTitle", "getArtist", "getAlbum", "getAlbumArtist"]] +
                 [("getDuration", "()J", 1)]),
                ("song-theme-locals", theme_locals, [(name, "()" + local_descriptor, 9) for name in theme_accessors]),
                ("song-view-model-local", ui + "\u052f", [("\u0529", local_descriptor, 2 | 8)]),
                ("song-saved-state-local", ui + "\u078c", [("\u037f", "()" + local_descriptor, 9)]),
                ("song-clipboard-local", "androidx/compose/ui/platform/CompositionLocalsKt",
                 [("getLocalClipboard", "()" + local_descriptor, 9)]),
                ("song-animation-content", "androidx/compose/animation/AnimatedContentKt", [
                    ("AnimatedContent", "(Ljava/lang/Object;Landroidx/compose/ui/Modifier;Lkotlin/jvm/functions/Function1;"
                     "Landroidx/compose/ui/Alignment;Ljava/lang/String;Lkotlin/jvm/functions/Function1;"
                     "Lkotlin/jvm/functions/Function4;" + composer + "II)V", 9),
                    ("togetherWith", "(Landroidx/compose/animation/EnterTransition;Landroidx/compose/animation/ExitTransition;)"
                     "Landroidx/compose/animation/ContentTransform;", 9)]),
                ("song-animation-visibility", "androidx/compose/animation/AnimatedVisibilityKt", [
                    ("AnimatedVisibility", "(Landroidx/compose/animation/core/MutableTransitionState;Landroidx/compose/ui/Modifier;"
                     "Landroidx/compose/animation/EnterTransition;Landroidx/compose/animation/ExitTransition;Ljava/lang/String;"
                     "Lkotlin/jvm/functions/Function3;" + composer + "II)V", 9)]),
                ("song-animation-transition-state", "androidx/compose/animation/core/MutableTransitionState", [
                    ("<init>", "(Ljava/lang/Object;)V", 1), ("setTargetState", "(Ljava/lang/Object;)V", 1)]),
                ("song-animation-spring", "androidx/compose/animation/core/AnimationSpecKt", [
                    ("spring$default", "(FFLjava/lang/Object;ILjava/lang/Object;)Landroidx/compose/animation/core/SpringSpec;", 9)]),
                ("song-animation-transitions", "androidx/compose/animation/EnterExitTransitionKt", [
                    ("fadeIn$default", "(Landroidx/compose/animation/core/FiniteAnimationSpec;FILjava/lang/Object;)"
                     "Landroidx/compose/animation/EnterTransition;", 9),
                    ("fadeOut$default", "(Landroidx/compose/animation/core/FiniteAnimationSpec;FILjava/lang/Object;)"
                     "Landroidx/compose/animation/ExitTransition;", 9),
                    ("slideInVertically", "(Landroidx/compose/animation/core/FiniteAnimationSpec;Lkotlin/jvm/functions/Function1;)"
                     "Landroidx/compose/animation/EnterTransition;", 9),
                    ("slideOutVertically", "(Landroidx/compose/animation/core/FiniteAnimationSpec;Lkotlin/jvm/functions/Function1;)"
                     "Landroidx/compose/animation/ExitTransition;", 9)]),
                ("song-animation-float", "androidx/compose/animation/core/AnimatableKt", [
                    ("Animatable$default", "(FFILjava/lang/Object;)Landroidx/compose/animation/core/Animatable;", 9)]),
                ("song-animation-state", "androidx/compose/animation/core/Animatable", [
                    ("getValue", "()Ljava/lang/Object;", 1),
                    ("snapTo", "(Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", 1),
                    ("animateTo$default", "(Landroidx/compose/animation/core/Animatable;Ljava/lang/Object;"
                     "Landroidx/compose/animation/core/AnimationSpec;Ljava/lang/Object;Lkotlin/jvm/functions/Function1;"
                     "Lkotlin/coroutines/Continuation;ILjava/lang/Object;)Ljava/lang/Object;", 9)]),
            ]
        for label, name, methods in contracts:
            dump(label, name)
            for method, descriptor, flags in methods:
                check(label + "." + method + descriptor, member_exists(name, method, descriptor, flags))
        dump("screen-route", "com/xuncorp/voxzen/ui/navigation/ScreenRoute")
        route_interface = "com/xuncorp/voxzen/ui/navigation/ScreenRoute"
        check("ScreenRoute extends NavKey", "androidx/navigation3/runtime/NavKey" in read(route_interface)["interfaces"])
        check("ArtistContent implements ScreenRoute", route_interface in read(ARTIST_ROUTE)["interfaces"])
        check("AlbumContent implements ScreenRoute", route_interface in read(ALBUM_ROUTE)["interfaces"])
        if "META-INF/MANIFEST.MF" in archive.namelist():
            (out / "manifest.txt").write_bytes(archive.read("META-INF/MANIFEST.MF"))

    report["passed"] = not report["errors"]
    (out / "evidence.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    # Escape Unicode on console so old Windows terminals preserve the exact evidence.
    print(json.dumps(report, ensure_ascii=True, indent=2))
    return 0 if report["passed"] else 1


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, ValueError, KeyError, zipfile.BadZipFile) as error:
        print(f"Host verification failed: {error}", file=sys.stderr)
        sys.exit(1)
