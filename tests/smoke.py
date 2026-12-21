"""Run functional checks with installed server libraries, without a game window or sound."""
import argparse
import os
from pathlib import Path
import queue
import re
import shutil
import subprocess
import threading
import time

ROOT = Path(__file__).resolve().parents[1]
INSTANCES = Path.home() / "curseforge/minecraft/Instances"
SERVERS = ROOT.parent / "Gash's Dedicated on Lan/verification-work"
PYLONS = ROOT.parent / "Gash's Super Pylons"
MOD = "gash_super_pylons_generators"
ADDON_VERSION = re.search(r"version = '([^']+)'", (ROOT / "build-common.gradle").read_text()).group(1)
PYLON = "gash_super_pylons:super_pylon"
JDK17 = next(Path.home().glob(".gradle/jdks/*/bin/java.exe"))
JDK21 = Path("C:/Program Files/Microsoft/jdk-21.0.12.8-hotspot/bin/java.exe")
JDK25 = Path("C:/Program Files/Java/jdk-25.0.2/bin/java.exe")
VERSIONS = {
    "20.1": (JDK17, "forge-1.20.1", SERVERS / "forge-1.20.1-47.4.10", 25751),
    "21": (JDK21, "neoforge-1.21.1", SERVERS / "neoforge-21.1.267", 25752),
    "26.1.2": (JDK25, "neoforge-26.1.2", SERVERS / "neoforge-26.1.2.109", 25753),
    "26.3": (JDK25, "neoforge-26.3", PYLONS / "artifacts/validation-1.3.0/installer-26.3", 25754),
}


class Server:
    def __init__(self, version, compat=False, use_installed=False, *, integration=True, addon_version=ADDON_VERSION, instance_name=None):
        self.version = version
        self.compat = compat
        self.full_pack = instance_name is not None
        java, module, distribution, port = VERSIONS[version]
        instance = INSTANCES / (instance_name or version)
        if instance_name == "LostLabs":
            distribution = ROOT / ".local/server-26.3.0.119"
        self.root = ROOT / ".local" / "server-tests" / (instance_name or version) / (("compat-" if compat else "base-") + str(time.time_ns()))
        self.root.mkdir(parents=True)
        libraries = distribution / "libraries"
        def link_or_copy(source, destination):
            try:
                os.link(source, destination)
            except OSError:
                shutil.copyfile(source, destination)
        shutil.copytree(libraries, self.root / "libraries", copy_function=link_or_copy)
        args = next(libraries.glob("net/*/*/*/win_args.txt"))
        shutil.copyfile(args, self.root / "win_args.txt")
        eula = INSTANCES / version / ".timelesss-2.5.1-tests/eula.txt"
        if not eula.exists() or "eula=true" not in eula.read_text(encoding="utf-8"):
            raise RuntimeError(f"Accepted test server EULA missing in {instance}")
        shutil.copyfile(eula, self.root / "eula.txt")
        mods = self.root / "mods"
        mods.mkdir()
        installed = instance / "mods"
        base_jars = list(installed.glob(f"gash_super_pylons-{module}-*.jar"))
        if len(base_jars) != 1:
            raise RuntimeError(f"Expected a single Super Pylons JAR in {installed}, found {base_jars}")
        shutil.copyfile(base_jars[0], mods / base_jars[0].name)
        if integration:
            for jar in installed.glob(f"gash_super_pylons_integrations-{module}-*.jar"):
                shutil.copyfile(jar, mods / jar.name)
        if instance_name:
            for jar in installed.glob("*.jar"):
                if not jar.name.startswith(f"{MOD}-") and not (mods / jar.name).exists():
                    link_or_copy(jar, mods / jar.name)
            shutil.copytree(instance / "config", self.root / "config", dirs_exist_ok=True)
        addon_dir = installed if use_installed else ROOT / module / "build/libs"
        addon = addon_dir / f"{MOD}-{module}-{addon_version}.jar"
        shutil.copyfile(addon, mods / addon.name)
        if compat and version == "26.1.2":
            fixtures = ROOT / ".local/oritech-26"
            if not any(fixtures.glob("oritech-*.jar")):
                raise RuntimeError(f"Copy Oritech and its dependencies into {fixtures}")
            for jar in fixtures.glob("*.jar"):
                shutil.copyfile(jar, mods / jar.name)
        elif compat:
            names = ["Mekanism-1.*.jar"]
            if version == "21":
                names += ["oritech-neoforge-*.jar", "architectury-*.jar", "geckolib-*.jar"]
            for pattern in names:
                for jar in (instance / "mods").glob(pattern):
                    shutil.copyfile(jar, mods / jar.name)
        (self.root / "options.txt").write_text("soundCategory_master:0.0\n", encoding="utf-8")
        (self.root / "server.properties").write_text(
            f"server-ip=127.0.0.1\nserver-port={port + (10 if compat else 0) + (20 if not integration else 0) + (30 if instance_name else 0)}\n"
            "online-mode=false\nlevel-type=minecraft:flat\nlevel-seed=12021\n"
            "spawn-protection=0\nview-distance=3\nsimulation-distance=3\ngenerate-structures=false\n"
            "pause-when-empty-seconds=-1\n", encoding="utf-8")
        self.java = java
        self.memory = "5G" if instance_name else "1600M"
        self.counter = 0
        self.start()

    def start(self):
        java = self.java
        self.commands = queue.Queue()
        self.process = subprocess.Popen(
            [str(java), "-Xms256M", f"-Xmx{self.memory}", "-XX:ActiveProcessorCount=3", "@win_args.txt", "nogui"],
            cwd=self.root, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            encoding="utf-8", errors="replace", bufsize=1, creationflags=subprocess.CREATE_NO_WINDOW,
            env={**os.environ, "JAVA_HOME": str(java.parent.parent)},
        )
        self.reader = threading.Thread(target=self.record, daemon=True)
        self.reader.start()

    def record(self):
        with (self.root / "validation.log").open("a", encoding="utf-8") as log:
            for line in self.process.stdout:
                log.write(line)
                log.flush()
                self.commands.put(line)
        self.commands.put(None)

    def command(self, value):
        self.process.stdin.write(value + "\n")
        self.process.stdin.flush()

    def wait(self, pattern, seconds):
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            try:
                line = self.commands.get(timeout=max(0.01, deadline - time.monotonic()))
            except queue.Empty:
                break
            if line is None:
                raise RuntimeError(f"Server exited. See {self.root / 'validation.log'}")
            if re.search(pattern, line):
                return line
        return None

    def ready(self):
        if not self.wait(r'Done \([0-9.]+s\)!', 420 if self.full_pack else 220):
            raise RuntimeError(f"Server startup timed out. See {self.root / 'validation.log'}")
        self.command("forceload add 0 0 127 15")
        self.command("scoreboard objectives add gspg_fe dummy")
        self.command("gamerule randomTickSpeed 0")
        self.command("gamerule minecraft:random_tick_speed 0")
        self.command("say GSPG_READY")
        assert self.wait("GSPG_READY", 90 if self.full_pack else 15), self.root

    def verify(self, check, label, attempts=18):
        self.counter += 1
        marker = f"GSPG_PASS_{self.counter:02d}"
        for _ in range(attempts * (5 if self.full_pack else 1)):
            if callable(check):
                check(marker)
            else:
                self.command(f"execute {check} run say {marker}")
            if self.wait(r"\[Server\] " + marker, 0.65):
                print(f"{self.version} PASS {label}", flush=True)
                return
        raise AssertionError(f"{label}. See {self.root / 'validation.log'}")

    def energy(self, pos, range_, label):
        def query(marker):
            self.command(f"execute store result score generator gspg_fe run data get block {pos} energy")
            self.command(f"execute if score generator gspg_fe matches {range_} run say {marker}")
        self.verify(query, label)

    def generator(self, pos, kind, upgrades="", extra=""):
        self.command(f'setblock {pos} {PYLON}{{upgrades:"{upgrades + "," if upgrades else ""}'
                     f'gspg:{kind}:0:0:0:0:0::-9223372036854775808"{extra}}}')

    def item(self, item):
        count = "Count:1b" if self.version == "20.1" else "count:1"
        return f',stored_count:1L,stored_item:{{id:"{item}",{count}}}'

    def stop(self):
        if self.process.poll() is None:
            try:
                self.command("stop")
            except OSError:
                pass  # The server may have closed its input during a startup failure.
            try:
                self.process.wait(timeout=30)
            except subprocess.TimeoutExpired:
                self.process.kill()
                self.process.wait()
        self.reader.join(timeout=5)


def exercise(server):
    server.ready()
    super_quantity = "super_upgrade,quantity_upgrade_1"
    server.generator("4 100 4", "REDSTONE", super_quantity, server.item("minecraft:redstone_block"))
    server.energy("4 100 4", "115200", "redstone block gives nine dusts' worth")
    server.generator("12 100 4", "SLIME", super_quantity, server.item("minecraft:slime_block"))
    server.energy("12 100 4", "172800", "slime block gives nine slimeballs' worth")
    server.generator("20 100 4", "REDSTONE", super_quantity + ",speed_upgrade_1", server.item("minecraft:redstone"))
    server.energy("20 100 4", "11636", "Speed and fuel consumption in Super + Quantity")
    server.generator("28 100 4", "COAL", super_quantity, server.item("minecraft:coal_block"))
    server.energy("28 100 4", "864000", "coal block uses nine furnace-fuel durations")
    template = '{FluidName:"minecraft:lava",Amount:1}' if server.version == "20.1" else (
        '{id:"minecraft:lava",amount:1}' if server.version == "21" else '{id:"minecraft:lava"}')
    server.generator("29 100 5", "COAL", extra=',fluid_amount:500L,fluid_template:' + template)
    server.verify("if data block 29 100 5 {fluid_amount:500L}", "Coal preserves lava saved by earlier builds")
    server.generator("30 100 6", "COAL")
    server.generator("30 100 7", "MAGMATIC", "extract_fluid_upgrade",
                     ',work_direction:"north",energy:10000000,fluid_amount:500L,fluid_template:' + template)

    server.generator("36 100 4", "SOLAR")
    server.command("setblock 37 101 4 minecraft:bedrock")
    server.generator("37 100 4", "SOLAR")
    server.command("setblock 38 101 4 minecraft:stone")
    server.generator("38 100 4", "SOLAR")
    server.energy("36 100 4", "35..", "solar with open sky")
    server.energy("37 100 4", "35..", "solar through bedrock")
    server.energy("38 100 4", "0", "solar blocked by stone")
    for pos in ["43 100 4", "45 100 4", "44 99 4", "44 101 4", "44 100 3", "44 100 5"]:
        server.command(f'setblock {pos} {PYLON}{{upgrades:"energy_upgrade_1,insert_energy_upgrade"}}')
    server.generator("44 100 4", "LIGHTNING", "super_upgrade")
    server.command("summon minecraft:lightning_bolt 44.5 101 4.5")
    for pos in ["43 100 4", "45 100 4", "44 99 4", "44 101 4", "44 100 3", "44 100 5"]:
        server.energy(pos, "1..", f"lightning power pushed through face at {pos}")
    server.command("setblock 52 99 4 minecraft:budding_amethyst")
    server.command("setblock 53 99 4 minecraft:small_amethyst_bud[facing=east]")
    server.generator("52 100 4", "BUDDING", "super_upgrade,speed_upgrade_6,quantity_upgrade_6", ',work_direction:"down"')
    server.energy("52 100 4", "8960000..", "Super budding generates from repeated growth attempts")
    server.verify(f"if block 52 100 4 {PYLON}", "budding did not replace pylon")
    server.verify("if block 51 99 4 minecraft:air if block 52 98 4 minecraft:air "
                  "if block 52 99 3 minecraft:air if block 52 99 5 minecraft:air "
                  "if block 53 99 4 minecraft:small_amethyst_bud[facing=east]",
                  "budding blocks growth on free faces and keeps existing buds from advancing")
    server.command("setblock 55 100 4 minecraft:budding_amethyst")
    server.generator("56 100 4", "BUDDING", "super_upgrade,speed_upgrade_6,quantity_upgrade_6")
    server.energy("56 100 4", "896000..", "budding generates from a horizontal neighbor with the default work face")
    server.verify(f"if block 56 100 4 {PYLON}", "horizontal budding did not replace pylon")
    server.verify("if data block 30 100 6 {fluid_amount:0L} if data block 30 100 7 {fluid_amount:500L}",
                  "Coal generator does not provide a tank for liquid transfers")
    if server.version == "21":
        server.command("tick freeze")
        server.generator("59 100 3", "MAGMATIC", extra=',fluid_amount:500L,fluid_template:' + template)
        server.command("tick step 20")
        server.verify("if data block 59 100 3 {fluid_amount:450L,energy:1200}",
                      "Magmatic consumes 50 mB in 20 ticks while generating 60 FE/t")
        server.command("tick unfreeze")
    server.generator("60 100 4", "MAGMATIC", super_quantity, ',fluid_amount:500L,fluid_template:' + template)
    server.energy("60 100 4", "12000", "500 mB of lava gives 200 ticks of magmatic power")
    server.verify("if data block 60 100 4 {fluid_amount:0L}", "magmatic consumed the lava")
    server.generator("68 100 4", "BIO", super_quantity,
                     server.item("minecraft:coal") + ',fluid_amount:500L,fluid_template:' + template)
    server.generator("69 100 6", "BIO")
    server.generator("69 100 7", "MAGMATIC", "extract_fluid_upgrade",
                     ',work_direction:"north",energy:10000000,fluid_amount:500L,fluid_template:' + template)
    server.verify('if data block 68 100 4 {stored_count:1L,stored_item:{id:"minecraft:coal"},fluid_amount:500L}',
                  "Bio preserves legacy lava and coal for extraction")
    server.energy("68 100 4", "0", "Bio produces no energy from either legacy lava or coal")
    server.verify("if data block 69 100 6 {fluid_amount:0L} if data block 69 100 7 {fluid_amount:500L}",
                  "Bio rejects incoming lava")
    chest_item = 'Count:1b' if server.version == "20.1" else 'count:1'
    server.command(f'setblock 70 100 8 minecraft:chest{{Items:[{{Slot:0b,id:"minecraft:redstone",{chest_item}}}]}}')
    server.generator("70 100 9", "BIO", "insert_item_upgrade", ',work_direction:"north"')
    server.command("setblock 72 100 8 minecraft:chest")
    server.generator("72 100 9", "BIO", "extract_item_upgrade",
                     ',work_direction:"north"' + server.item("minecraft:coal"))
    server.verify('if data block 72 100 9 {stored_count:0L} if data block 72 100 8 {Items:[{id:"minecraft:coal"}]}',
                  "Bio allows automation to extract items stored before the update")
    server.verify('if data block 70 100 9 {stored_count:0L} if data block 70 100 8 {Items:[{id:"minecraft:redstone"}]}',
                  "Bio rejects incoming items even with Insert Items installed")
    if server.compat and server.version in ("21", "26.1.2"):
        server.generator("76 100 4", "BIO", super_quantity, server.item("oritech:solid_biofuel"))
        server.energy("76 100 4", "0", "Bio no longer burns the Oritech solid biofuel in old saves")
        server.verify('if data block 76 100 4 {stored_count:1L,stored_item:{id:"oritech:solid_biofuel"}}',
                      "Bio preserves the old solid biofuel for extraction")
        rate = 256 if server.version == "21" else 512
        oil = template.replace("minecraft:lava", "oritech:still_oil")
        diesel = template.replace("minecraft:lava", "oritech:still_diesel")
        server.generator("76 100 6", "BIO", extra=",energy:100000000")
        server.generator("76 100 7", "BIO", "extract_fluid_upgrade",
                         ',work_direction:"north",energy:100000000,fluid_amount:250L,fluid_template:' + oil)
        server.verify("if data block 76 100 6 {fluid_amount:250L} if data block 76 100 7 {fluid_amount:0L}",
                      "Bio accepts the Fuel Generator's oil through the liquid port")
        server.generator("78 100 4", "BIO", super_quantity, ',fluid_amount:250L,fluid_template:' + oil)
        server.energy("78 100 4", str(2 * 20 * rate), "250 mB of oil yield two native 100 mB fuel batches")
        server.verify("if data block 78 100 4 {fluid_amount:50L}", "Bio keeps the incomplete 50 mB batch")
        server.generator("79 100 4", "BIO", super_quantity, ',fluid_amount:100L,fluid_template:' + diesel)
        server.energy("79 100 4", str(80 * rate), "100 mB of diesel yield 80 ticks at the native power")
        liquid = template.replace("minecraft:lava", "oritech:still_biofuel")
        server.generator("77 100 4", "BIO", super_quantity, ',fluid_amount:500L,fluid_template:' + liquid)
        server.verify("if data block 77 100 4 {fluid_amount:500L}",
                      "Bio retains legacy liquid biofuel for extraction")
        server.energy("77 100 4", "0", "Bio produces no energy from the Oritech Fuel Generator's liquid biofuel")
    if server.compat and server.version in ("20.1", "21"):
        server.command(f'setblock 84 100 4 {PYLON}{{upgrades:"super_upgrade,quantity_upgrade_1,'
                       'gspg:BIO:0:0:0:0:10:mekanism/hydrogen:-9223372036854775808"}')
        server.energy("84 100 4", "800" if server.version == "20.1" else "2000",
                      "10 mB of hydrogen give the native Mekanism output for this loader")
        if server.version == "21":
            server.command(f'setblock 85 100 4 {PYLON}{{upgrades:"super_upgrade,quantity_upgrade_1,'
                           'gspg:BIO:0:0:0:0:3:mekanism/ethene:-9223372036854775808"}')
            server.energy("85 100 4", "84600", "3 mB of ethene give 3 times 40 ticks at 705 FE per tick")
        server.command(f'setblock 86 100 8 {PYLON}{{energy:100000000,work_direction:"south",'
                       'upgrades:"extract_fluid_upgrade,gspg:BIO:0:0:0:0:1000:mekanism/oxygen:-9223372036854775808"}')
        server.generator("86 100 9", "BIO", extra=",energy:100000000")
        if server.version == "21":
            server.command("tick freeze")
        server.command(f'setblock 80 100 8 {PYLON}{{energy:100000000,upgrades:"storage_upgrade_6,'
                       'gspg:BIO:0:0:0:0:200000:mekanism/hydrogen:-9223372036854775808"}')
        server.command(f'setblock 80 100 9 {PYLON}{{energy:100000000,work_direction:"north",'
                       'upgrades:"insert_fluid_upgrade,storage_upgrade_1,gspg:BIO:0:0:0:0:0::-9223372036854775808"}')
        if server.version == "21":
            server.command("tick step 1")
            server.verify('if data block 80 100 9 {upgrades:"insert_fluid_upgrade,storage_upgrade_1,'
                          'gspg:BIO:0:0:0:0:1000:mekanism/hydrogen:-9223372036854775808"}',
                          "Capacity I transfers exactly 1,000 mB of chemical per tick")
            server.command("tick unfreeze")
        server.verify('if data block 80 100 9 {upgrades:"insert_fluid_upgrade,storage_upgrade_1,'
                      'gspg:BIO:0:0:0:0:64000:mekanism/hydrogen:-9223372036854775808"}',
                      "Insert Fluids pulls chemicals up to the Capacity I limit", attempts=30)
        server.verify('if data block 80 100 8 {upgrades:"storage_upgrade_6,'
                      'gspg:BIO:0:0:0:0:136000:mekanism/hydrogen:-9223372036854775808"}',
                      "chemical transfer conserves the remaining gas")
        server.command(f'setblock 84 100 8 {PYLON}{{energy:100000000,work_direction:"south",'
                       'upgrades:"extract_fluid_upgrade,storage_upgrade_1,'
                       'gspg:BIO:0:0:0:0:64000:mekanism/hydrogen:-9223372036854775808"}')
        server.generator("84 100 9", "BIO", extra=",energy:100000000")
        server.verify('if data block 84 100 9 {upgrades:"gspg:BIO:0:0:0:0:32000:'
                      'mekanism/hydrogen:-9223372036854775808"}',
                      "Extract Fluids fills the default chemical tank", attempts=30)
        server.verify('if data block 86 100 9 {upgrades:"gspg:BIO:0:0:0:0:0::-9223372036854775808"}',
                      "Bio rejects non-fuel Mekanism chemicals through the chemical port")
    server.generator("92 100 4", "LIGHTNING", "super_upgrade,speed_upgrade_6,quantity_upgrade_6")
    server.command("weather thunder 30")
    server.energy("92 100 4", "35840000..", "Super Lightning forces a strike with Quantity VI during a storm")
    server.command("weather clear 30")
    server.generator("100 100 4", "REDSTONE", super_quantity, server.item("minecraft:redstone") + ",energy:999990")
    server.energy("100 100 4", "1000000", "Energy I buffer caps the generated charge")
    server.generator("108 100 4", "REDSTONE", super_quantity + ",energy_upgrade_2",
                     server.item("minecraft:redstone") + ",energy:1000000")
    server.energy("108 100 4", "1012800", "Energy II increases the default generator buffer")
    server.command("reload")
    assert server.wait(r"Loaded (?:.* recipes|.* recipe priority overrides)", 30), server.root
    log = (server.root / "validation.log").read_text(encoding="utf-8")
    assert "Parsing error loading recipe gash_super_pylons_generators:" not in log
    assert "Mekanism chemical support is unavailable" not in log
    assert "Mekanism gas support is unavailable" not in log
    print(f"{server.version} passed. Log: {server.root / 'validation.log'}", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version", choices=VERSIONS)
    parser.add_argument("--compat", action="store_true")
    parser.add_argument("--installed", action="store_true", help="Copy the addon JAR from the instance mods directory")
    args = parser.parse_args()
    test = Server(args.version, args.compat, args.installed)
    try:
        exercise(test)
    finally:
        test.stop()
