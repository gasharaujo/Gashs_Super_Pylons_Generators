"""Verify generator synchronization and restart persistence in an isolated save."""
import argparse

from smoke import ADDON_VERSION, PYLON, Server, VERSIONS


def record(server, pos, kind, native=None):
    server.command(f"data get block {pos} upgrades")
    line = server.wait(r"has the following block data", 90 if server.full_pack else 10)
    assert line and f"gspg:{kind}:" in line, f"Generator missing from serialized upgrades: {line}"
    if native:
        assert native in line, f"Native upgrade missing: {line}"
    return line


def exercise(server, integration):
    server.ready()
    namespace = "gash_super_pylons_generators"
    solar = f"gspg:SOLAR:0:0:0:0:0::-9223372036854775808:{namespace}:solar_generator|{namespace}:solar_generator"
    integration_token = ",gspi=u:1" if integration else ""
    server.command(f'setblock 4 100 4 {PYLON}{{upgrades:"speed_upgrade_1,{solar}{integration_token}"}}')
    server.energy("4 100 4", "70..", "solar generates with Speed I")
    line = record(server, "4 100 4", "SOLAR", "speed_upgrade_1")
    assert solar in line and integration_token in line, line
    server.command("setblock 4 101 4 minecraft:stone")
    server.generator("12 100 4", "REDSTONE", "super_upgrade,quantity_upgrade_1", server.item("minecraft:redstone") + ",energy:999990")
    server.energy("12 100 4", "1000000", "redstone buffer fills and preserves loaded fuel")
    record(server, "12 100 4", "REDSTONE", "quantity_upgrade_1")
    server.command("save-all flush")
    assert server.wait(r"Saved the game", 90 if server.full_pack else 30), server.root
    server.stop()
    server.start()
    server.ready()
    line = record(server, "4 100 4", "SOLAR", "speed_upgrade_1")
    assert solar in line and integration_token in line, line
    record(server, "12 100 4", "REDSTONE", "quantity_upgrade_1")
    server.energy("12 100 4", "1000000", "stored energy survived restart")
    server.command("data merge block 12 100 4 {energy:0}")
    server.energy("12 100 4", "12790", "remaining consumed fuel survives restart")
    server.command("setblock 4 101 4 minecraft:air")
    server.energy("4 100 4", "1000..", "solar resumes generation after server restart")
    print(f"{server.version} PASS restart with saved generator identity, fuel, FE and native upgrades. {server.root}", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version", choices=VERSIONS)
    parser.add_argument("--no-integration", action="store_true")
    parser.add_argument("--addon-version", default=ADDON_VERSION)
    parser.add_argument("--instance", choices=["LostLabs"])
    args = parser.parse_args()
    if args.instance and args.version != "26.3":
        parser.error("LostLabs requires Minecraft 26.3")
    server = Server(args.version, integration=not args.no_integration, addon_version=args.addon_version, instance_name=args.instance)
    try:
        exercise(server, not args.no_integration)
    finally:
        server.stop()
